"""Reject silently omitted 1.21.1 Java modules; semantic/runtime checks remain separate."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PROTECTION_HEROES = ("GuandaoWarriorEchoEntity", "RomanLegionaryEchoEntity", "VikingBerserkerEchoEntity")
# Old APIs are deliberately replaced, not missing gameplay. Each replacement must still exist.
ADAPTERS = {
    # Forge 1.20.1 reads the original capability's NBT directly instead of using data components.
    "MobEnchantAccess": ("MobEnchantRelic", "MobEnchantBookMixin", "MobEnchantRemovalMixin",
                         "MobEnchantMixinPlugin", "MobEnchantRecallSelfTest"),
    # 1.20.1 projects NBT views through the six original mobs. Its two loader hooks
    # cover the equipment scan and durability without the 1.21 component API.
    "EchoEquipment": ("EchoGearState", "EchoGearAttributeMixin", "EchoGearDurabilityMixin"),
    # 1.20.1 applies Unbreaking in ItemStack.hurt, before the later
    # EnchantmentHelper.processDurabilityChange entry point existed.
    "EchoGearEnchantmentMixin": ("EchoGearDurabilityMixin", "EchoGearState"),
    "EquippedEchoAnimal": ("EchoGearState", "EchoWarriorEntity"),
    "EchoGearUpdateInvoker": ("EchoGearInvoker",),
    "GearCombatSelfTest": ("EchoGearSelfTest",),
    "AutomatedTestPauseController": ("AutomatedTestController", "JoinPausePolicy"),
    "CompatSelfTestCommand": ("HeroLifecycleSelfTest", "HeroDiskRestartSelfTest", "ExplorationSelfTest"),
    "CreativeSummonerInsertionSender": ("InventoryInsertionClient", "InventoryNetwork"),
    "CreativeSummonerDestructionSender": ("InventoryNetwork", "CreativeDestructionRequest"),
    "ClientScreenHooks": ("EchoClient1201Fabric", "EchoClient1201Forge"),
    "CreativeSummonerDestructionPayload": ("CreativeDestructionRequest",),
    "CreativeSummonerInsertionPayload": ("CreativeInsertRequest", "CreativeInsertReply"),
    "EchoProgressionPayload": ("EchoProgressionPacket",),
    "TunerPayload": ("EchoNetworking1201Fabric", "EchoNetworking1201Forge"),
    # Forge 1.20.1 and Fabric still apply the return from getDamageAfterMagicAbsorb.
    # The shared hook adjusts formation and talents, then each hero applies its own skill.
    "EchoProtection": ("LivingEntityMixin", "FormationAura", "EchoTalentSystem", *PROTECTION_HEROES),
}
# Lootr's modern archaeology API is only integrated on the verified 1.21.1 line.
# Do not manufacture 1.20.1 stubs or silently claim compatibility with its older API.
VERSION_ONLY = {
    # Thaumaturge rune components are only available on the 1.21.1 line here.
    "EchoArmorPowers",
    "LootrArchaeology", "LootrMixinPlugin", "LootrSharedArchaeologyMixin", "LootrArchaeologySelfTest",
}
for packet in ("RecallPet", "SummonPet", "TeleportPetToPlayer", "DirectTeleportPetToPlayer",
               "ReleaseRecalledPet", "RevivePet", "HealPet", "DeletePetData",
               "SetPriority", "RequestPetData", "AreaRecall"):
    ADAPTERS[f"TbfNeoforge{packet}PacketMixin"] = (
        f"TbfForge{packet}PacketMixin", f"TbfFabric{packet}PacketMixin")


def audit() -> None:
    source = {p.stem.removesuffix("1211") for p in (ROOT / "versions/1.21.1/common/src").rglob("*.java")}
    target = {p.stem.removesuffix("1201") for p in (ROOT / "versions/1.20.1").glob("*/src/**/*.java")}
    missing = source - target - ADAPTERS.keys() - VERSION_ONLY
    assert VERSION_ONLY <= source and not VERSION_ONLY & target, "Review version-specific integration scope"
    assert not missing, f"Unaccounted source modules: {sorted(missing)}"
    for name, replacements in ADAPTERS.items():
        assert name in source, f"Stale adapter explanation: {name}"
        assert set(replacements) <= target, f"Missing adapter for {name}: {set(replacements) - target}"
    compat = ROOT / "versions/1.20.1/common/src/main/java/com/yuriscat/echowarrior/compat"
    wear = (compat / "mixin/EchoGearDurabilityMixin1201.java").read_text(encoding="utf-8")
    assert all(token in wear for token in ('@WrapOperation(method = "hurtAndBreak"', 'ItemStack;hurt(',
                                          'wearSlot(stack)', 'EchoGearWear.scale(')), "Check legacy Unbreaking hook"
    shared = (compat / "mixin/LivingEntityMixin1201.java").read_text(encoding="utf-8")
    assert '@Inject(method = "getDamageAfterMagicAbsorb", at = @At("RETURN")' in shared
    for modifier in ("FormationAura1201", "EchoTalentSystem1201"):
        assert shared.count(f"{modifier}.modifyFinalIncomingDamage(") == 1, f"Check {modifier} protection hook"
    for hero in PROTECTION_HEROES:
        body = (compat / "entity" / f"{hero}1201.java").read_text(encoding="utf-8")
        assert body.count("super.getDamageAfterMagicAbsorb(") == 1, f"Check {hero} protection delegation"
    print(f"PASS source coverage: {len(source)} modules accounted for; {len(ADAPTERS)} explicit old-API adapters.")


if __name__ == "__main__":
    audit()
