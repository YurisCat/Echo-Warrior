package com.yuriscat.echowarrior.compat.integration;

import java.util.*;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.*;
import org.spongepowered.asm.service.MixinService;

/** Optional targets are inspected as bytecode; no optional classes are linked at bootstrap. */
public final class PetCollarMixinPlugin1201 implements IMixinConfigPlugin {
    @Override public void onLoad(String pkg) {}
    @Override public List<String> getMixins() {
        List<String> result = new ArrayList<>();
        add(result, "PetHomeDataMixin1201", "com.github.yzqdev.pethome.server.entity.CitadelEntityData");
        add(result, "PetHomeUtilityMixin1201", "com.github.yzqdev.pethome.server.entity.TameableUtils");
        add(result, "DomesticationDataMixin1201", "com.github.alexthe666.citadel.server.entity.CitadelEntityData");
        add(result, "DomesticationUtilityMixin1201", "com.github.alexthe668.domesticationinnovation.server.entity.TameableUtils");
        add(result, "PetHomeNetMixin1201", "com.github.yzqdev.pethome.server.item.NetItem");
        add(result, "DomesticationEnchantmentGuardMixin1201", "com.github.alexthe668.domesticationinnovation.server.entity.TameableUtils");
        add(result, "PetHomeRequestGuardMixin1201", "com.github.yzqdev.pethome.server.misc.DIWorldData");
        add(result, "PetHomeRequestGuardMixin1201", "com.github.yzqdev.pethome.server.misc.PHWorldData");
        add(result, "DomesticationRequestGuardMixin1201", "com.github.alexthe668.domesticationinnovation.server.misc.DIWorldData");
        add(result, "PetHomeInteractionGuardMixin1201", "com.github.yzqdev.pethome.server.handler.EntityInteractHandler");
        add(result, "DomesticationInteractionGuardMixin1201", "com.github.alexthe668.domesticationinnovation.server.CommonProxy");
        add(result, "PetHomeFabricInteractionGuardMixin1201", "com.github.yzqdev.pethome.server.event.PlayerInteractEntityHandler");
        addLegacyTracker(result, "PetHomeCollarTrackerMixin1201", "com.github.yzqdev.pethome.server.misc.CollarTickTracker");
        addLegacyTracker(result, "DomesticationCollarTrackerMixin1201", "com.github.alexthe668.domesticationinnovation.server.misc.CollarTickTracker");
        add(result, "PetHomeCompassTrackingMixin1201", "com.github.yzqdev.pethome.server.misc.PetCompassTracker");
        String compass = "com.github.yzqdev.pethome.server.misc.PetCompassTeleport";
        add(result, declares(compass, "teleportPetToPlayer", ";Z)Z")
                ? "PetHomeCompassResultMixin1201" : "PetHomeCompassActionMixin1201", compass);
        addServerPacketGuard(result);
        add(result, "PetHomeNetProjectileMixin1201", "com.github.yzqdev.pethome.server.entity.NetEntity");
        try {
            MixinService.getService().getBytecodeProvider().getClassNode("com.github.yzqdev.pethome.network.PropertiesMessage$Handler");
            result.add("PetHomeForgePacketAuthorityMixin1201");
        } catch (ClassNotFoundException | java.io.IOException notForge) {
            String properties = "com.github.yzqdev.pethome.network.PropertiesMessage";
            if (declares(properties, "handleEntityTagUpdateFromClient", ";)V"))
                result.add("PetHomeFabricTagMixin1201");
            else add(result, "PetHomePacketAuthorityMixin1201", properties);
            add(result, "PetHomePacketAuthorityMixin1201", "com.github.yzqdev.pethome.network.EntityDataTagUpdatePacket");
        }
        add(result, "CitadelPacketAuthorityMixin1201", "com.github.alexthe666.citadel.server.message.PropertiesMessage$Handler");
        return result;
    }
    private static void add(List<String> result, String mixin, String target) {
        try {
            if (!result.contains(mixin) && MixinService.getService().getBytecodeProvider().getClassNode(target) != null) result.add(mixin);
        } catch (ClassNotFoundException | java.io.IOException absent) { /* optional mod absent */ }
    }
    private static void addInteraction(List<String> result, String mixin, String target, int arguments) {
        try {
            var node = MixinService.getService().getBytecodeProvider().getClassNode(target);
            if (node.methods.stream().anyMatch(m -> m.name.equals("onInteractWithEntity")
                    && org.objectweb.asm.Type.getArgumentTypes(m.desc).length == arguments)) result.add(mixin);
        } catch (ClassNotFoundException | java.io.IOException absent) { /* optional target */ }
    }
    private static void addLegacyTracker(List<String> result, String mixin, String target) {
        try {
            var node = MixinService.getService().getBytecodeProvider()
                    .getClassNode(target);
            for (var method : node.methods) {
                if (!method.name.equals("tick") || !method.desc.equals("()V")) continue;
                for (var insn : method.instructions) {
                    if (insn instanceof org.objectweb.asm.tree.MethodInsnNode call
                            && call.owner.equals("java/util/Map") && call.name.equals("keySet")
                            && call.desc.equals("()Ljava/util/Set;")) { result.add(mixin); return; }
                }
            }
        } catch (ClassNotFoundException | java.io.IOException absent) { /* optional target */ }
    }
    private static boolean declares(String target, String name, String suffix) {
        try {
            ClassNode node = MixinService.getService().getBytecodeProvider().getClassNode(target);
            return node != null && node.methods.stream().anyMatch(method -> method.name.equals(name)
                    && method.desc.endsWith(suffix) && (method.access & org.objectweb.asm.Opcodes.ACC_STATIC) != 0);
        } catch (ClassNotFoundException | java.io.IOException absent) { return false; }
    }

    @Override public boolean shouldApplyMixin(String target, String mixin) {
        // getMixins() entries bypass this predicate. Keep these two selectors in the JSON list so
        // forwarding methods on split TameableUtils builds do not register duplicate or missing hooks.
        if (mixin.endsWith("PetHomeOwnershipMixin1201")) return declares(target, "hasSameOwnerAsOneWay", ";)Z");
        if (mixin.endsWith("PetHomeEnchantmentGuardMixin1201")) return declares(target, "onUpdateEnchants", ";)V");
        return true;
    }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    private static void addServerPacketGuard(List<String> result) {
        if (org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().getSide()
                != org.spongepowered.asm.mixin.MixinEnvironment.Side.SERVER) return;
        try {
            var node = MixinService.getService().getBytecodeProvider()
                    .getClassNode("com.github.yzqdev.pethome.network.PropertiesMessage");
            if (node.methods.stream().anyMatch(PetCollarMixinPlugin1201::clientPacketHandler))
                result.add("PetHomeServerPacketMixin1201");
        } catch (ClassNotFoundException | java.io.IOException absent) { /* optional Fabric implementation */ }
    }

    private static boolean clientPacketHandler(org.objectweb.asm.tree.MethodNode method) {
        if ((method.access & org.objectweb.asm.Opcodes.ACC_STATIC) == 0) return false;
        return method.name.equals("handleClient") && method.desc.equals("(Lcom/github/yzqdev/pethome/network/PropertiesMessage;)V")
                || method.name.equals("handleEntityTagUpdateFromServer") && (method.desc.equals("(Lnet/minecraft/class_2487;)V")
                || method.desc.equals("(Lnet/minecraft/nbt/CompoundTag;)V"));
    }

    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {
        if (!mixin.endsWith("PetHomeServerPacketMixin1201")) return;
        // A HEAD cancellation still leaves LocalPlayer -> Player verification in the
        // original body. Remove only this client-only body on the dedicated server.
        for (var method : node.methods) {
            if (!clientPacketHandler(method)) continue;
            method.instructions.clear();
            method.instructions.add(new org.objectweb.asm.tree.InsnNode(org.objectweb.asm.Opcodes.RETURN));
            method.tryCatchBlocks.clear();
            if (method.localVariables != null) method.localVariables.clear();
            method.visibleLocalVariableAnnotations = null;
            method.invisibleLocalVariableAnnotations = null;
            method.maxStack = 0;
            method.maxLocals = 1;
        }
    }
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
