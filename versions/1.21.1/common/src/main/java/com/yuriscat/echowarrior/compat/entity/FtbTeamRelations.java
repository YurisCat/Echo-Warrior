package com.yuriscat.echowarrior.compat.entity;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.util.Optional;
import java.util.UUID;

import static java.lang.invoke.MethodType.methodType;

/** Optional FTB Teams API. Cache the public methods, never a server manager or a player's rank. */
final class FtbTeamRelations {
    private static final String PACKAGE = "dev.ftb.mods.ftbteams.api.";
    private static final System.Logger LOG = System.getLogger("echo_warrior.ftbteams");
    private static final Api API = load();

    private record Api(MethodHandle instance, MethodHandle loaded, MethodHandle manager,
                       MethodHandle teamForPlayer, MethodHandle rankForPlayer) {
        boolean recognizes(Object teams, UUID owner, UUID other) throws Throwable {
            Optional<?> team = (Optional<?>) teamForPlayer.invoke(teams, owner);
            if (team.isEmpty()) return false;
            Enum<?> rank = (Enum<?>) rankForPlayer.invoke(team.get(), other);
            // FTB also places pending invitations above ALLY in its numeric rank order.
            return switch (rank.name()) {
                case "OWNER", "OFFICER", "MEMBER", "ALLY" -> true;
                default -> false;
            };
        }
    }

    private static Api load() {
        var loader = FtbTeamRelations.class.getClassLoader();
        try {
            var entry = Class.forName(PACKAGE + "FTBTeamsAPI", false, loader);
            var api = Class.forName(PACKAGE + "FTBTeamsAPI$API", false, loader);
            var manager = Class.forName(PACKAGE + "TeamManager", false, loader);
            var team = Class.forName(PACKAGE + "Team", false, loader);
            var rank = Class.forName(PACKAGE + "TeamRank", false, loader);
            var methods = MethodHandles.publicLookup();
            return new Api(methods.findStatic(entry, "api", methodType(api)),
                    methods.findVirtual(api, "isManagerLoaded", methodType(boolean.class)),
                    methods.findVirtual(api, "getManager", methodType(manager)),
                    methods.findVirtual(manager, "getTeamForPlayerID", methodType(Optional.class, UUID.class)),
                    methods.findVirtual(team, "getRankForPlayer", methodType(rank, UUID.class)));
        } catch (ClassNotFoundException absent) {
            if (!(PACKAGE + "FTBTeamsAPI").equals(absent.getMessage())) {
                LOG.log(System.Logger.Level.WARNING, "Incomplete FTB Teams API", absent);
            }
        } catch (ReflectiveOperationException | LinkageError incompatible) {
            LOG.log(System.Logger.Level.WARNING, "Unsupported FTB Teams API", incompatible);
        }
        return null;
    }

    static boolean isAvailable() {
        return API != null;
    }

    static boolean areAllied(UUID owner, UUID other) {
        // Same-owner protection is handled by the normal combat policy.
        if (API == null || owner == null || other == null || owner.equals(other)) return false;
        try {
            Object instance = API.instance.invoke();
            if (instance == null || !(boolean) API.loaded.invoke(instance)) return false;
            Object teams = API.manager.invoke(instance);
            return API.recognizes(teams, owner, other) || API.recognizes(teams, other, owner);
        } catch (RuntimeException | Error failure) {
            throw failure;
        } catch (Throwable failure) {
            throw new IllegalStateException("FTB Teams relation lookup failed", failure);
        }
    }
}
