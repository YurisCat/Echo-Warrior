"""Guard bounded compass indexing and event-driven archaeology on the compatibility lines."""

import json
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]


def method(source: str, name: str) -> str:
    matches = list(re.finditer(r"^[ \t]+(?:(?:public|private)\s+)?(?:static\s+)?[^\n{]+\b" + name + r"\([^;]*?\)\s*\{", source, re.M))
    assert matches, f"Missing method: {name}"
    match = matches[-1]
    start = match.end()
    depth = 1
    for end in range(start, len(source)):
        depth += (source[end] == "{") - (source[end] == "}")
        if depth == 0:
            return source[start:end]
    raise AssertionError(f"Unclosed method: {name}")


def audit() -> None:
    for version, suffix in (("1.21.1", "1211"), ("1.20.1", "1201")):
        base = ROOT / "versions" / version / "common/src/main"
        java = base / "java/com/yuriscat/echowarrior/compat"
        saved = (java / f"world/BattlefieldSavedData{suffix}.java").read_text(encoding="utf-8")
        for name in ("findActiveByCenter", "nearestActive", "removeBrushableAt", "trackedBrushablesInChunk"):
            body = method(saved, name)
            assert "this.regions.get(" in body, f"{version}/{name}: missing region lookup"
            assert "this.regions.values()" not in body and "this.regions.entrySet()" not in body, (
                f"{version}/{name}: global region scan on gameplay path")
        assert "Math.floorDiv" in method(saved, "findActiveByCenter"), "Negative region coordinates need floor division"
        assert "maximumDistance / regionSize" in method(saved, "nearestActive"), "Search must respect radius"
        assert "this.regions.values()" in method(saved, "nearestKnownActive"), "Admin locate must remain global"
        assert "nearestActive(" not in method(saved, "nearestKnownActive"), "Admin locate must not walk a world-sized grid"

        system = (java / f"world/BattlefieldSystem{suffix}.java").read_text(encoding="utf-8")
        assert "detectRemovedBrushables" not in system, f"{version}: global block polling returned"
        assert "reconcileLoadedChunk(level, chunk)" in method(system, "noteChunk"), "Missing legacy-save repair"
        reconcile = method(system, "reconcileLoadedChunk")
        assert "trackedBrushablesInChunk(chunk.getPos())" in reconcile and "chunk.getBlockState(pos)" in reconcile
        assert "getChunk" not in reconcile and "hasChunk" not in reconcile, "Repair must only read supplied loaded chunk"
        assert "isBrushable(replacement)" in method(system, "onBrushableRemoved"), "Replacing with another brushable still counts"
        mixin_name = f"BlockBehaviourMixin{suffix}"
        mixins = json.loads((base / f"resources/echo_warrior_{suffix}.mixins.json").read_text(encoding="utf-8"))
        assert mixin_name in mixins["mixins"], "Removal hook must run on dedicated servers"
        hook = (java / f"mixin/{mixin_name}.java").read_text(encoding="utf-8")
        assert 'method = "onRemove"' in hook and f"BattlefieldSystem{suffix}.onBrushableRemoved" in hook
        test = (java / f"world/BattlefieldPerformanceSelfTest{suffix}.java").read_text(encoding="utf-8")
        assert "forbidFullScan" in test and "regions.lookups == 49" in test and "regions.lookups == 1" in test
        assert "level.setBlock(relic, Blocks.GRASS_BLOCK.defaultBlockState(), 3)" in test, "Test must invoke actual removal"
        entry = java / ("command/CompatSelfTestCommand1211.java" if suffix == "1211" else "EchoWarrior1201.java")
        assert f"BattlefieldPerformanceSelfTest{suffix}.run(" in entry.read_text(encoding="utf-8")
        print(f"PASS {version}: bounded index, event removal, local reload repair, runtime self-test wired")

    for version, suffix, java in (
        ("26.1.2", "", ROOT / "common/src/main/java/com/yuriscat/echowarrior/world"),
        ("26.3", "", ROOT / "versions/26.3/common/src/main/java/com/yuriscat/echowarrior/world"),
        ("1.21.1", "1211", ROOT / "versions/1.21.1/common/src/main/java/com/yuriscat/echowarrior/compat/world"),
        ("1.20.1", "1201", ROOT / "versions/1.20.1/common/src/main/java/com/yuriscat/echowarrior/compat/world"),
    ):
        compass = (java / f"EchoCompassSystem{suffix}.java").read_text(encoding="utf-8")
        assert not re.search(r"\.(?:getChunk\w*|hasChunk\w*|requestForceGeneration)\(", compass), f"{version}: compass accesses chunks"
        assert "SEARCH_INTERVAL = 40L" in compass, f"{version}: compass search frequency changed"
        system = (java / f"BattlefieldSystem{suffix}.java").read_text(encoding="utf-8")
        assert not re.search(r"\.(?:getChunk|getChunkAt|getChunkFuture|hasChunk|hasChunkAt|join|managedBlock)\(",
                             system), f"{version}: blocking or holder-only chunk access returned"
        assert "getChunkNow(" in method(system, "isSafeSite"), f"{version}: safety reads need ready FULL chunks"
        safety = method(system, "isSafeSite")
        assert safety.index("getChunkNow(") < safety.index("getBiome("), f"{version}: readiness must precede biome reads"
        assert "loaded.getAllReferences()" in safety and "structureManager()" not in system, f"{version}: use ready chunk structure references once per chunk"
        assert "data.isFarEnoughFromKnownSites(center, 512.0)" in safety, f"{version}: all placement paths need the same spacing gate"
        assert system.count("placeSite(level,") == 2, f"{version}: review every production placement entry"
        for caller in ("tryPreparedAttempt", "findAndPlace"):
            body = method(system, caller)
            assert body.index("isSafeSite(") < body.index("placeSite("), f"{version}/{caller}: shared gate bypassed"
        assert "activeAttempt.chunks.close()" in method(system, "clear"), f"{version}: shutdown must release tickets"
        progress = method(system, "tickPreparedGeneration")
        assert "State.WAITING" in progress and "finally" in progress and "attempt.chunks.close()" in progress
        assert "level.getChunkSource().getChunkNow(chunk.x" in system, f"{version}: readiness backend must not load"
        assert "new GenerationAttempt(" in method(system, "tickReplacementGeneration")
        assert "new GenerationAttempt(" in method(system, "tickForcedGeneration"), f"{version}: admin must share bounded preparation"
        assert "data.retryReplacement(job.originCenter(), now + 1200L)" in system, f"{version}: crowded jobs must be retained with backoff"
        assert "getChunk" not in method(system, "hasReplacementRegion"), f"{version}: crowded-area preflight must be metadata only"
        lease = (java / f"BattlefieldChunkPreparation{suffix}.java").read_text(encoding="utf-8")
        normalized = lease.replace("compat.", "").replace(suffix, "") if suffix else lease
        reference = (ROOT / "common/src/main/java/com/yuriscat/echowarrior/world/BattlefieldChunkPreparation.java").read_text(encoding="utf-8")
        assert normalized == reference, f"{version}: lease engine drifted across versions"
        assert "targets.size() > 9" in lease and "REQUEST_INTERVAL = 10" in lease and "TIMEOUT = 600" in lease
        test = (java / f"BattlefieldChunkPreparationSelfTest{suffix}.java").read_text(encoding="utf-8")
        assert "failRetain" in test and "backend.loaded.remove(4L)" in test and "Set.of(999L)" in test
        acceptance = (java / f"BattlefieldGenerationSelfTest{suffix}.java").read_text(encoding="utf-8")
        assert "getChunkNow" in acceptance and "fixture.removeBrushableAt" in acceptance
        assert "fixture.replacementJobCount() == 1" in acceptance and "dormant.attempts() == 1" in acceptance
        assert f"BattlefieldGenerationSelfTest{suffix}.tick(server)" in system
        assert "TicketType.FORCED" not in system, f"{version}: generation must not share another owner's ticket type"
        print(f"PASS {version}: bounded chunk preparation, nonblocking reads, retry preservation, cleanup and regression coverage")

    for base, fabric, neo, system in (
        (ROOT, "fabric/src/main/java/com/yuriscat/echowarrior/fabric/FabricEventRegistrar.java",
         "neoforge/src/main/java/com/yuriscat/echowarrior/neoforge/NeoForgeEventRegistrar.java", "BattlefieldSystem"),
        (ROOT / "versions/1.21.1", "fabric/src/main/java/com/yuriscat/echowarrior/compat/fabric/EchoWarrior1211Fabric.java",
         "neoforge/src/main/java/com/yuriscat/echowarrior/compat/neoforge/EchoWarrior1211NeoForge.java", "BattlefieldSystem1211"),
    ):
        assert re.search(r"SERVER_STOPPING\.register\(server -> [\w.]*" + system + r"\.clear\(\)\)",
                         (base / fabric).read_text(encoding="utf-8"))
        assert re.search(r"ServerStoppingEvent event\) -> [\w.]*" + system + r"\.clear\(\)",
                         (base / neo).read_text(encoding="utf-8"))
    stop = (ROOT / "versions/1.20.1/common/src/main/java/com/yuriscat/echowarrior/compat/mixin/MinecraftServerMixin1201.java").read_text(encoding="utf-8")
    assert '@Inject(method = "stopServer", at = @At("HEAD"))' in stop and "BattlefieldSystem1201.clear();" in stop


if __name__ == "__main__":
    audit()
