package com.jax3.starterpets.command;

import com.jax3.starterpets.companion.Companions;
import com.jax3.starterpets.companion.Progression;
import com.jax3.starterpets.network.Net;
import com.jax3.starterpets.network.OpenStarterPayload;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Collection;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /starterpets}:
 * <ul>
 *   <li>{@code starter}: opens the starter screen, for a player who hasn't picked a starter.</li>
 *   <li>{@code reset [players]} (operators): releases their companions and lets them pick a starter again.</li>
 *   <li>{@code xp <amount>} and {@code friendship <amount>} (operators): adds to the companions near you.</li>
 * </ul>
 */
public final class StarterPetsCommand {
    public static final String NAME = "starterpets";

    private StarterPetsCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(NAME)
                .then(Commands.literal("starter").executes(StarterPetsCommand::starter))
                .then(Commands.literal("reset").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(ctx -> reset(ctx, List.of(ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("players", EntityArgument.players())
                                .executes(ctx -> reset(ctx, EntityArgument.getPlayers(ctx, "players")))))
                .then(Commands.literal("xp").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, 100000))
                                .executes(ctx -> xp(ctx, IntegerArgumentType.getInteger(ctx, "amount")))))
                .then(Commands.literal("friendship").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("amount", IntegerArgumentType.integer(-100, 100))
                                .executes(ctx -> friendship(ctx, IntegerArgumentType.getInteger(ctx, "amount"))))));
    }

    private static int starter(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (Companions.records(player).claimed) {
            ctx.getSource().sendFailure(Component.translatable("starterpets.message.already_claimed"));
            return 0;
        }
        Net.send(player, new OpenStarterPayload());
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> players) {
        for (ServerPlayer player : players) Companions.reset(player);
        ctx.getSource().sendSuccess(() -> Component.translatable("starterpets.command.reset", players.size()), true);
        return players.size();
    }

    private static int xp(CommandContext<CommandSourceStack> ctx, int amount) throws CommandSyntaxException {
        List<Mob> companions = Companions.nearby(ctx.getSource().getPlayerOrException(), 32);
        companions.forEach(mob -> Progression.addXp(mob, amount));
        ctx.getSource().sendSuccess(() -> Component.translatable("starterpets.command.xp", amount, companions.size()), false);
        return companions.size();
    }

    private static int friendship(CommandContext<CommandSourceStack> ctx, int amount) throws CommandSyntaxException {
        List<Mob> companions = Companions.nearby(ctx.getSource().getPlayerOrException(), 32);
        companions.forEach(mob -> Progression.addFriendship(mob, amount, 1.0));
        ctx.getSource().sendSuccess(() -> Component.translatable("starterpets.command.friendship", amount, companions.size()), false);
        return companions.size();
    }
}
