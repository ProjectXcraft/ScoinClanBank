package fr.swordcraft.scoin;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.*;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public class ScoinMod implements ModInitializer {

    public static final String MOD_ID = "scoin";

    // Item ID: scoin:s_coin (nom visible via lang: "S coin")
    public static final Item S_COIN = Registry.register(
            Registries.ITEM,
            new Identifier(MOD_ID, "s_coin"),
            new Item(new Item.Settings())
    );

    public static final ItemGroup SCOIN_GROUP = Registry.register(
            Registries.ITEM_GROUP,
            new Identifier(MOD_ID, "group"),
            FabricItemGroup.builder()
                    .displayName(Text.translatable("itemGroup.scoin"))
                    .icon(() -> new ItemStack(S_COIN))
                    .entries((ctx, entries) -> entries.add(S_COIN))
                    .build()
    );

    @Override
    public void onInitialize() {

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {

            dispatcher.register(literal("scoin")

                    // -------- ADMIN: give coins --------
                    .then(literal("give")
                            .requires(src -> src.hasPermissionLevel(2))
                            .then(argument("targets", EntityArgumentType.players())
                                    .then(argument("amount", IntegerArgumentType.integer(1, 64000))
                                            .executes(ctx -> {
                                                Collection<ServerPlayerEntity> targets = EntityArgumentType.getPlayers(ctx, "targets");
                                                int amount = IntegerArgumentType.getInteger(ctx, "amount");

                                                int total = 0;
                                                for (ServerPlayerEntity p : targets) total += give(p, amount);

                                                final int totalFinal = total;
                                                ctx.getSource().sendFeedback(
                                                        () -> Text.literal("✅ Donné " + totalFinal + " S coin(s)."),
                                                        true
                                                );
                                                return 1;
                                            })))))

                    // -------- ADMIN: count coins in inventory --------
                    .then(literal("count")
                            .requires(src -> src.hasPermissionLevel(2))
                            .then(argument("target", EntityArgumentType.player())
                                    .executes(ctx -> {
                                        ServerPlayerEntity p = EntityArgumentType.getPlayer(ctx, "target");
                                        int c = countCoins(p);
                                        ctx.getSource().sendFeedback(
                                                () -> Text.literal("💰 " + p.getName().getString() + " a " + c + " S coin(s) en inventaire."),
                                                false
                                        );
                                        return c;
                                    })))

                    // -------- ADMIN: set the 2 clans --------
                    .then(literal("clans")
                            .requires(src -> src.hasPermissionLevel(2))
                            .then(literal("set")
                                    .then(argument("clan1", StringArgumentType.word())
                                            .then(argument("clan2", StringArgumentType.word())
                                                    .executes(ctx -> {
                                                        MinecraftServer server = ctx.getSource().getServer();
                                                        ScoinBankState bank = ScoinBankState.get(server);

                                                        String c1 = StringArgumentType.getString(ctx, "clan1");
                                                        String c2 = StringArgumentType.getString(ctx, "clan2");

                                                        bank.setTwoClans(c1, c2);

                                                        ctx.getSource().sendFeedback(
                                                                () -> Text.literal("✅ Clans configurés: " + c1 + " / " + c2),
                                                                true
                                                        );
                                                        return 1;
                                                    }))))))

                    // -------- CLAN: join / force / info --------
                    .then(literal("clan")
                            .then(literal("join")
                                    .then(argument("name", StringArgumentType.word())
                                            .executes(ctx -> {
                                                ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                                ScoinBankState bank = ScoinBankState.get(ctx.getSource().getServer());

                                                if (!bank.clansConfigured()) {
                                                    ctx.getSource().sendFeedback(
                                                            () -> Text.literal("❌ Clans non configurés. Admin: /scoin clans set <a> <b>"),
                                                            false
                                                    );
                                                    return 0;
                                                }

                                                String clan = StringArgumentType.getString(ctx, "name");
                                                if (!bank.isValidClan(clan)) {
                                                    ctx.getSource().sendFeedback(
                                                            () -> Text.literal("❌ Clan invalide. Clans: " + bank.getClans()),
                                                            false
                                                    );
                                                    return 0;
                                                }

                                                if (bank.hasClan(p.getUuid())) {
                                                    ctx.getSource().sendFeedback(
                                                            () -> Text.literal("❌ Tu es déjà dans un clan: " + bank.getClan(p.getUuid())),
                                                            false
                                                    );
                                                    return 0;
                                                }

                                                boolean ok = bank.joinClan(p.getUuid(), clan);
                                                if (!ok) {
                                                    ctx.getSource().sendFeedback(() -> Text.literal("❌ Impossible de rejoindre ce clan."), false);
                                                    return 0;
                                                }

                                                ctx.getSource().sendFeedback(
                                                        () -> Text.literal("✅ Tu as rejoint le clan: " + bank.getClan(p.getUuid())),
                                                        false
                                                );
                                                return 1;
                                            }))))

                            .then(literal("info")
                                    .executes(ctx -> {
                                        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                        ScoinBankState bank = ScoinBankState.get(ctx.getSource().getServer());

                                        if (!bank.clansConfigured()) {
                                            ctx.getSource().sendFeedback(() -> Text.literal("Clans non configurés."), false);
                                            return 0;
                                        }
                                        if (!bank.hasClan(p.getUuid())) {
                                            ctx.getSource().sendFeedback(() -> Text.literal("Tu n'es dans aucun clan. /scoin clan join <nom>"), false);
                                            return 0;
                                        }

                                        String clan = bank.getClan(p.getUuid());
                                        long bal = bank.balance(clan);
                                        ctx.getSource().sendFeedback(() -> Text.literal("Ton clan: " + clan + " | Solde: " + bal), false);
                                        return 1;
                                    }))

                            .then(literal("force")
                                    .requires(src -> src.hasPermissionLevel(2))
                                    .then(argument("target", EntityArgumentType.player())
                                            .then(argument("name", StringArgumentType.word())
                                                    .executes(ctx -> {
                                                        ServerPlayerEntity target = EntityArgumentType.getPlayer(ctx, "target");
                                                        String clan = StringArgumentType.getString(ctx, "name");

                                                        ScoinBankState bank = ScoinBankState.get(ctx.getSource().getServer());
                                                        if (!bank.clansConfigured()) {
                                                            ctx.getSource().sendFeedback(() -> Text.literal("Clans non configurés. /scoin clans set <a> <b>"), true);
                                                            return 0;
                                                        }
                                                        if (!bank.isValidClan(clan)) {
                                                            ctx.getSource().sendFeedback(() -> Text.literal("Clan invalide. Clans: " + bank.getClans()), true);
                                                            return 0;
                                                        }

                                                        bank.forceSetClan(target.getUuid(), clan);
                                                        ctx.getSource().sendFeedback(
                                                                () -> Text.literal("✅ " + target.getName().getString() + " -> " + bank.getClan(target.getUuid())),
                                                                true
                                                        );
                                                        return 1;
                                                    }))))))

                    // -------- CASH: deposit to clan --------
                    .then(literal("cash")
                            .then(literal("all")
                                    .executes(ctx -> cash(ctx.getSource(), true, 0)))
                            .then(argument("amount", IntegerArgumentType.integer(1, 64000))
                                    .executes(ctx -> {
                                        int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                        return cash(ctx.getSource(), false, amount);
                                    })))

                    // -------- Player: balance --------
                    .then(literal("balance")
                            .executes(ctx -> {
                                ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                ScoinBankState bank = ScoinBankState.get(ctx.getSource().getServer());

                                if (!bank.clansConfigured()) {
                                    ctx.getSource().sendFeedback(() -> Text.literal("Clans non configurés."), false);
                                    return 0;
                                }
                                if (!bank.hasClan(p.getUuid())) {
                                    ctx.getSource().sendFeedback(() -> Text.literal("Tu n'es dans aucun clan. /scoin clan join <nom>"), false);
                                    return 0;
                                }

                                String clan = bank.getClan(p.getUuid());
                                long bal = bank.balance(clan);
                                ctx.getSource().sendFeedback(() -> Text.literal("Solde clan " + clan + ": " + bal + " S coin(s)"), false);
                                return 1;
                            }))

                    // -------- Any: top --------
                    .then(literal("top")
                            .executes(ctx -> showTop(ctx.getSource())))

                    // -------- ADMIN: season --------
                    .then(literal("season")
                            .requires(src -> src.hasPermissionLevel(2))
                            .then(literal("end")
                                    .executes(ctx -> {
                                        MinecraftServer server = ctx.getSource().getServer();
                                        ScoinBankState bank = ScoinBankState.get(server);

                                        if (!bank.clansConfigured()) {
                                            ctx.getSource().sendFeedback(() -> Text.literal("Clans non configurés."), true);
                                            return 0;
                                        }

                                        bank.setSeasonLocked(true);

                                        Map.Entry<String, Long> winner = bank.allBalances().entrySet().stream()
                                                .max(Map.Entry.comparingByValue())
                                                .orElse(null);

                                        if (winner == null) {
                                            server.getPlayerManager().broadcast(Text.literal("Fin de saison: aucun clan."), false);
                                            return 1;
                                        }

                                        server.getPlayerManager().broadcast(
                                                Text.literal("🏆 FIN DE SAISON - Vainqueur: " + winner.getKey() + " avec " + winner.getValue() + " S coin(s)"),
                                                false
                                        );
                                        return 1;
                                    }))

                            .then(literal("reset")
                                    .executes(ctx -> {
                                        ScoinBankState bank = ScoinBankState.get(ctx.getSource().getServer());
                                        if (!bank.clansConfigured()) {
                                            ctx.getSource().sendFeedback(() -> Text.literal("Clans non configurés."), true);
                                            return 0;
                                        }
                                        bank.resetSeasonKeepClans();
                                        ctx.getSource().sendFeedback(() -> Text.literal("✅ Saison reset (soldes à 0, clans conservés)."), true);
                                        return 1;
                                    }))

                            .then(literal("resetall")
                                    .executes(ctx -> {
                                        ScoinBankState bank = ScoinBankState.get(ctx.getSource().getServer());
                                        if (!bank.clansConfigured()) {
                                            ctx.getSource().sendFeedback(() -> Text.literal("Clans non configurés."), true);
                                            return 0;
                                        }
                                        bank.resetSeasonKeepClans();
                                        bank.clearAllMembers();
                                        ctx.getSource().sendFeedback(() -> Text.literal("✅ Saison reset + membres effacés (les joueurs pourront re-join)."), true);
                                        return 1;
                                    })))
            );

        });
    }

    // ----- inventory helpers -----

    private static int give(ServerPlayerEntity player, int amount) {
        int remaining = amount;
        int given = 0;

        while (remaining > 0) {
            int toGive = Math.min(64, remaining);
            ItemStack stack = new ItemStack(S_COIN, toGive);

            boolean inserted = player.getInventory().insertStack(stack);
            if (!inserted) {
                player.dropItem(stack, false);
            }

            given += toGive;
            remaining -= toGive;
        }

        return given;
    }

    private static int countCoins(ServerPlayerEntity player) {
        int total = 0;
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack st = player.getInventory().getStack(i);
            if (!st.isEmpty() && st.isOf(S_COIN)) total += st.getCount();
        }
        return total;
    }

    private static void removeCoins(ServerPlayerEntity player, int amount) {
        int remaining = amount;
        for (int i = 0; i < player.getInventory().size(); i++) {
            if (remaining <= 0) break;
            ItemStack st = player.getInventory().getStack(i);
            if (st.isEmpty() || !st.isOf(S_COIN)) continue;

            int take = Math.min(st.getCount(), remaining);
            st.decrement(take);
            remaining -= take;
        }
    }

    // ----- banking -----

    private static int cash(ServerCommandSource source, boolean all, int amount) {
        ServerPlayerEntity p = source.getPlayerOrThrow();
        ScoinBankState bank = ScoinBankState.get(source.getServer());

        if (!bank.clansConfigured()) {
            source.sendFeedback(() -> Text.literal("❌ Clans non configurés. Admin: /scoin clans set <a> <b>"), false);
            return 0;
        }
        if (bank.isSeasonLocked()) {
            source.sendFeedback(() -> Text.literal("❌ Saison terminée: encaissement bloqué."), false);
            return 0;
        }
        if (!bank.hasClan(p.getUuid())) {
            source.sendFeedback(() -> Text.literal("❌ Tu n'es dans aucun clan. /scoin clan join <nom>"), false);
            return 0;
        }

        int have = countCoins(p);
        if (have <= 0) {
            source.sendFeedback(() -> Text.literal("Tu n'as aucun S coin à encaisser."), false);
            return 0;
        }

        int toCash = all ? have : amount;
        if (have < toCash) {
            source.sendFeedback(() -> Text.literal("Tu n'as que " + have + " S coin(s)."), false);
            return 0;
        }

        removeCoins(p, toCash);

        String clan = bank.getClan(p.getUuid());
        bank.addToClan(clan, toCash);

        long newBal = bank.balance(clan);
        source.sendFeedback(() -> Text.literal("✅ Encaisse: " + toCash + " -> clan " + clan + " (solde: " + newBal + ")"), false);

        return 1;
    }

    private static int showTop(ServerCommandSource source) {
        ScoinBankState bank = ScoinBankState.get(source.getServer());

        if (!bank.clansConfigured()) {
            source.sendFeedback(() -> Text.literal("Clans non configurés."), false);
            return 0;
        }

        List<Map.Entry<String, Long>> entries = new ArrayList<>(bank.allBalances().entrySet());
        entries.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));

        source.sendFeedback(() -> Text.literal("=== Top clans (S coin) ==="), false);
        for (int i = 0; i < entries.size(); i++) {
            int rank = i + 1;
            String line = rank + ") " + entries.get(i).getKey() + " = " + entries.get(i).getValue();
            final String lineFinal = line;
            source.sendFeedback(() -> Text.literal(lineFinal), false);
        }
        return 1;
    }
}
