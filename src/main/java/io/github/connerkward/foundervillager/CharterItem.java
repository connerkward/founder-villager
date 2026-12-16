package io.github.connerkward.foundervillager;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;

/**
 * Founder's Charter. Sneak + use on the ground marks the site (shown in the tooltip); use on one of your recruits sends
 * them there to found a camp, and the charter is spent.
 */
public final class CharterItem extends Item {
    public CharterItem(Properties p) { super(p); }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player p = ctx.getPlayer();
        if (p == null || !p.isShiftKeyDown()) return InteractionResult.PASS;
        if (ctx.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        ServerLevel level = (ServerLevel) ctx.getLevel();
        BlockPos site = ctx.getClickedPos().relative(ctx.getClickedFace());
        if (!ctx.getLevel().getBlockState(ctx.getClickedPos()).isFaceSturdy(level, ctx.getClickedPos(), ctx.getClickedFace())) { p.displayClientMessage(Component.literal("Mark solid ground."), true); return InteractionResult.FAIL; }
        String problem = FounderService.siteProblem(level, site);
        if (problem != null) { p.displayClientMessage(Component.literal(problem), true); return InteractionResult.FAIL; }
        ctx.getItemInHand().set(FounderRegistry.SITE.get(), GlobalPos.of(level.dimension(), site));
        p.displayClientMessage(Component.literal("Site marked at " + site.toShortString() + ". Use the charter on a recruit of yours."), true);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof AbstractRecruitEntity r)) return InteractionResult.PASS;
        if (player.level().isClientSide()) return InteractionResult.SUCCESS;
        GlobalPos site = stack.get(FounderRegistry.SITE.get());
        if (site == null) { player.displayClientMessage(Component.literal("Sneak + use the charter on the ground first, to mark where the camp goes."), true); return InteractionResult.FAIL; }
        String name = FoundingRules.campName(stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME) ? stack.getHoverName().getString() : null);
        String err = FounderVillagerMod.SERVICE.order((ServerLevel) player.level(), (ServerPlayer) player, r, site, name);
        if (err != null) { player.displayClientMessage(Component.literal(err), true); return InteractionResult.FAIL; }
        player.displayClientMessage(Component.literal("Your recruit sets out to found " + name + "."), true);
        if (!player.getAbilities().instabuild) stack.shrink(1);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        GlobalPos site = stack.get(FounderRegistry.SITE.get());
        tip.add(Component.literal(site == null ? "Sneak + use on the ground to mark a site." : "Site: " + site.pos().toShortString()).withStyle(net.minecraft.ChatFormatting.GRAY));
        tip.add(Component.literal("Use on a recruit of yours to send them there.").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
