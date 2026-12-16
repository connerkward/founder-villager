package io.github.connerkward.foundervillager;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** {@code /foundervillager send <recruit> <pos> [name]} (op): the charter's order without the item, and {@code status}. */
public final class FounderCommands {
    @SubscribeEvent
    public void onCommands(RegisterCommandsEvent e) {
        var send = Commands.literal("send").requires(s -> s.hasPermission(2))
                .then(Commands.argument("recruit", EntityArgument.entity())
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(c -> send(c.getSource(), EntityArgument.getEntity(c, "recruit"), BlockPosArgument.getLoadedBlockPos(c, "pos"), "Founder's Camp"))
                                .then(Commands.argument("name", StringArgumentType.string())
                                        .executes(c -> send(c.getSource(), EntityArgument.getEntity(c, "recruit"), BlockPosArgument.getLoadedBlockPos(c, "pos"), StringArgumentType.getString(c, "name"))))));
        e.getDispatcher().register(Commands.literal("foundervillager").then(send)
                .then(Commands.literal("status").executes(c -> {
                    c.getSource().sendSuccess(() -> Component.literal(FounderVillagerMod.SERVICE.active() + " founder(s) on the road; " + CampsData.get(c.getSource().getServer()).camps.size() + " camp(s) founded"), false);
                    return 1;
                })));
    }

    private static int send(CommandSourceStack src, Entity e, BlockPos pos, String name) {
        if (!(e instanceof AbstractRecruitEntity r)) { src.sendFailure(Component.literal("That is not a recruit.")); return 0; }
        ServerPlayer owner = src.getEntity() instanceof ServerPlayer p ? p : null;
        String err = FounderVillagerMod.SERVICE.order(src.getLevel(), owner, r, GlobalPos.of(src.getLevel().dimension(), pos), name);
        if (err != null) { src.sendFailure(Component.literal(err)); return 0; }
        src.sendSuccess(() -> Component.literal("Founder sent to " + pos.toShortString() + " for " + name), true);
        return 1;
    }
}
