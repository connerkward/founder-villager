package io.github.connerkward.foundervillager;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import io.github.connerkward.foundervillager.FoundingRules.Progress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Sends recruits to found camps. An order is kept on the recruit itself (persistent data), so a restart does not lose
 * it; each second the service checks every founder, and founds the camp when one gets there.
 */
public final class FounderService {
    static final String TAG = "tradewind_founder_villager";
    static final int CHECK_TICKS = 20;
    static final double ARRIVE_RADIUS = 5.0;

    record Order(UUID recruit, UUID owner, GlobalPos site, String name, long startTick) {}

    private final Map<UUID, Order> orders = new HashMap<>();

    /** Why the recruit cannot take the order, or null. */
    String check(ServerPlayer p, AbstractRecruitEntity r) {
        if (FounderConfig.ownerOnly() && (r.getOwnerUUID() == null || !r.getOwnerUUID().equals(p.getUUID()))) return "That recruit does not serve you.";
        if (orders.containsKey(r.getUUID())) return "That recruit is already on a founding mission.";
        return null;
    }

    /** The site problem at {@code pos}, or null when a camp may go there. */
    static String siteProblem(ServerLevel level, BlockPos pos) {
        boolean liquid = !level.getFluidState(pos).isEmpty() || !level.getFluidState(pos.below()).isEmpty();
        int clear = 0;
        for (int i = 0; i < 5; i++) { if (level.getBlockState(pos.above(i)).getCollisionShape(level, pos.above(i)).isEmpty()) clear++; else break; }
        boolean solidAbove = !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
        boolean far = FoundingRules.farEnough(pos.getX(), pos.getZ(), CampsData.get(level.getServer()).inDimension(level.dimension().location().toString()), FounderConfig.minSpacing())
                && !GrowingBridge.townNear(level, pos, FounderConfig.minSpacing());
        return FoundingRules.siteProblem(liquid, solidAbove, clear, far);
    }

    /** Sends the recruit to the site. Returns an error message for the player, or null when the order stands. */
    public String order(ServerLevel level, ServerPlayer owner, AbstractRecruitEntity r, GlobalPos site, String name) {
        String problem = owner == null ? null : check(owner, r);
        if (problem != null) return problem;
        if (!site.dimension().equals(level.dimension())) return "The charter's site is in another dimension.";
        String sp = siteProblem(level, site.pos());
        if (sp != null) return sp;
        Order o = new Order(r.getUUID(), owner == null ? new UUID(0, 0) : owner.getUUID(), site, name, level.getGameTime());
        orders.put(r.getUUID(), o);
        CompoundTag t = new CompoundTag();
        t.putLong("pos", site.pos().asLong());
        t.putString("dim", site.dimension().location().toString());
        t.putString("name", name);
        t.putUUID("owner", o.owner());
        t.putLong("start", o.startTick());
        r.getPersistentData().put(TAG, t);
        walk(r, site.pos());
        FounderVillagerMod.LOG.info("founder {} sent to {} for camp '{}'", r.getUUID(), site.pos().toShortString(), name);
        return null;
    }

    private static void walk(AbstractRecruitEntity r, BlockPos site) {
        r.clearTarget();
        r.setHoldPos(new Vec3(site.getX() + 0.5, site.getY(), site.getZ() + 0.5));
        r.setFollowState(3);
        r.setShouldMount(false);
    }

    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof AbstractRecruitEntity r) || !r.getPersistentData().contains(TAG)) return;
        CompoundTag t = r.getPersistentData().getCompound(TAG);
        ResourceKey<net.minecraft.world.level.Level> dim = ResourceKey.create(Registries.DIMENSION, net.minecraft.resources.ResourceLocation.parse(t.getString("dim")));
        orders.put(r.getUUID(), new Order(r.getUUID(), t.getUUID("owner"), GlobalPos.of(dim, BlockPos.of(t.getLong("pos"))), t.getString("name"), t.getLong("start")));
    }

    @SubscribeEvent
    public void onTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (orders.isEmpty() || server.getTickCount() % CHECK_TICKS != 0) return;
        for (Iterator<Order> it = orders.values().iterator(); it.hasNext(); ) {
            Order o = it.next();
            ServerLevel level = server.getLevel(o.site().dimension());
            if (level == null) continue;
            Entity ent = level.getEntity(o.recruit());
            if (!(ent instanceof AbstractRecruitEntity r) || !r.isAlive()) {
                if (ent != null || level.getGameTime() - o.startTick() > FounderConfig.timeoutSeconds() * 20L) { it.remove(); if (ent != null) r(ent).getPersistentData().remove(TAG); }
                continue;
            }
            BlockPos site = o.site().pos();
            Progress p = FoundingRules.progress(r.getX() - (site.getX() + 0.5), r.getZ() - (site.getZ() + 0.5), level.getGameTime() - o.startTick(),
                    ARRIVE_RADIUS, FounderConfig.timeoutSeconds() * 20L);
            if (p == Progress.WALKING) {
                if (r.getFollowState() != 3) walk(r, site); // something else (the owner) gave an order: take it as cancelled
                continue;
            }
            it.remove();
            r.getPersistentData().remove(TAG);
            ServerPlayer owner = server.getPlayerList().getPlayer(o.owner());
            if (p == Progress.TIMED_OUT) { tell(owner, "Your founder gave up before reaching the site."); continue; }
            found(level, r, o, owner);
        }
    }

    private static Entity r(Entity e) { return e; }

    private static void found(ServerLevel level, AbstractRecruitEntity r, Order o, ServerPlayer owner) {
        BlockPos site = o.site().pos();
        String sp = siteProblem(level, site);
        if (sp != null && !sp.contains("close")) { tell(owner, "The founder could not camp at the site: " + sp); return; }
        Camp.place(level, site);
        String townId = GrowingBridge.register(level, site, o.owner());
        CampsData.get(level.getServer()).add(level.dimension().location().toString(), site, o.name());
        r.setHoldPos(new Vec3(site.getX() + 0.5, site.getY(), site.getZ() + 0.5));
        r.setFollowState(2);
        FounderVillagerMod.LOG.info("camp '{}' founded at {}{}", o.name(), site.toShortString(), townId == null ? "" : " (growing town " + townId + ")");
        tell(owner, o.name() + " is founded at " + site.toShortString() + (townId == null ? "." : ", and will grow."));
    }

    private static void tell(ServerPlayer p, String msg) { if (p != null) p.sendSystemMessage(Component.literal(msg)); }

    int active() { return orders.size(); }
}
