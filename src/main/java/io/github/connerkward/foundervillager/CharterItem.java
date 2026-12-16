package io.github.connerkward.foundervillager;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Founder's Charter. Sneak + use on the ground marks the site. Use on a recruit of yours: the first one is the founder;
 * each further recruit signs on as a settler (up to {@code maxSettlers}). Use it in the air, or on the founder again, to
 * send them all; the charter is spent. Settlers who are unarmed become villagers of the new town; armed ones guard it.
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
        p.displayClientMessage(Component.literal("Site marked at " + site.toShortString() + ". Use the charter on a recruit of yours: the first is the founder."), true);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof AbstractRecruitEntity r)) return InteractionResult.PASS;
        if (player.level().isClientSide()) return InteractionResult.SUCCESS;
        ServerLevel level = (ServerLevel) player.level();
        GlobalPos site = stack.get(FounderRegistry.SITE.get());
        if (site == null) { player.displayClientMessage(Component.literal("Sneak + use the charter on the ground first, to mark where the camp goes."), true); return InteractionResult.FAIL; }
        CompoundTag crew = stack.getOrDefault(FounderRegistry.CREW.get(), new CompoundTag());
        UUID founder = crew.hasUUID("founder") ? crew.getUUID("founder") : null;
        if (founder == null) {
            String err = FounderVillagerMod.SERVICE.check((ServerPlayer) player, r);
            if (err != null) { player.displayClientMessage(Component.literal(err), true); return InteractionResult.FAIL; }
            crew.putUUID("founder", r.getUUID());
            crew.put("settlers", new ListTag());
            stack.set(FounderRegistry.CREW.get(), crew);
            player.displayClientMessage(Component.literal("Founder chosen. Use the charter on up to " + FounderConfig.maxSettlers() + " more recruits to sign them on as settlers, then use it in the air to send them."), true);
            return InteractionResult.SUCCESS;
        }
        if (r.getUUID().equals(founder)) return send(level, (ServerPlayer) player, stack, site, crew);
        List<UUID> signed = settlers(crew);
        boolean owned = !FounderConfig.ownerOnly() || (r.getOwnerUUID() != null && r.getOwnerUUID().equals(player.getUUID()));
        String err = FoundingRules.signOnProblem(signed.size(), FounderConfig.maxSettlers(), owned, false, signed.contains(r.getUUID()), FounderVillagerMod.SERVICE.busy(r.getUUID()));
        if (err != null) { player.displayClientMessage(Component.literal(err), true); return InteractionResult.FAIL; }
        signed.add(r.getUUID());
        crew.put("settlers", toList(signed));
        stack.set(FounderRegistry.CREW.get(), crew);
        FoundingRules.Role role = FoundingRules.settlerRole(FounderService.armed(r));
        player.displayClientMessage(Component.literal("Signed on as a settler (" + (role == FoundingRules.Role.GUARD ? "will guard the camp" : "will become a villager") + "). "
                + signed.size() + "/" + FounderConfig.maxSettlers() + ". Use the charter in the air to send them."), true);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        CompoundTag crew = stack.get(FounderRegistry.CREW.get());
        GlobalPos site = stack.get(FounderRegistry.SITE.get());
        if (level.isClientSide() || player.isShiftKeyDown() || crew == null || !crew.hasUUID("founder") || site == null) return InteractionResultHolder.pass(stack);
        send((ServerLevel) level, (ServerPlayer) player, stack, site, crew);
        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    private InteractionResult send(ServerLevel level, ServerPlayer player, ItemStack stack, GlobalPos site, CompoundTag crew) {
        Entity f = level.getEntity(crew.getUUID("founder"));
        if (!(f instanceof AbstractRecruitEntity founder)) { player.displayClientMessage(Component.literal("The founder is not nearby (it must be loaded)."), true); return InteractionResult.FAIL; }
        List<AbstractRecruitEntity> settlers = new ArrayList<>();
        for (UUID id : settlers(crew)) if (level.getEntity(id) instanceof AbstractRecruitEntity s) settlers.add(s);
        String name = FoundingRules.campName(stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME) ? stack.getHoverName().getString() : null);
        String err = FounderVillagerMod.SERVICE.order(level, player, founder, settlers, site, name);
        if (err != null) { player.displayClientMessage(Component.literal(err), true); return InteractionResult.FAIL; }
        player.displayClientMessage(Component.literal("Your founder sets out to found " + name + " with " + settlers.size() + " settler(s)."), true);
        if (!player.getAbilities().instabuild) stack.shrink(1);
        else stack.remove(FounderRegistry.CREW.get());
        return InteractionResult.SUCCESS;
    }

    private static List<UUID> settlers(CompoundTag crew) {
        List<UUID> out = new ArrayList<>();
        for (net.minecraft.nbt.Tag t : crew.getList("settlers", net.minecraft.nbt.Tag.TAG_INT_ARRAY)) out.add(NbtUtils.loadUUID(t));
        return out;
    }

    private static ListTag toList(List<UUID> ids) {
        ListTag l = new ListTag();
        for (UUID id : ids) l.add(NbtUtils.createUUID(id));
        return l;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        GlobalPos site = stack.get(FounderRegistry.SITE.get());
        CompoundTag crew = stack.get(FounderRegistry.CREW.get());
        tip.add(Component.literal(site == null ? "Sneak + use on the ground to mark a site." : "Site: " + site.pos().toShortString()).withStyle(net.minecraft.ChatFormatting.GRAY));
        tip.add(Component.literal(crew == null || !crew.hasUUID("founder") ? "Use on a recruit: the first is the founder, more sign on as settlers." : "Founder chosen, " + settlers(crew).size() + " settler(s). Use in the air to send them.").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
