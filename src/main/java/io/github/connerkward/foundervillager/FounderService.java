package io.github.connerkward.foundervillager;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import io.github.connerkward.foundervillager.FoundingRules.Progress;
import io.github.connerkward.foundervillager.FoundingRules.Role;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Sends recruits to found camps and settles the people who go with them. Orders live on the recruits themselves
 * (persistent data), so a restart does not lose them; each second the service checks every founder and settler.
 *
 * <p>Settlers walk to the camp. When the camp exists and they are within 8 blocks, an unarmed recruit becomes a
 * villager (unemployed, keeps its name, takes a job from the camp's composter or any other workstation) and an armed
 * one stays a recruit and holds a post beside the camp. The role is fixed when the order is given.
 */
public final class FounderService {
    static final String TAG = "tradewind_founder_villager";
    static final String TAG_SETTLER = "tradewind_founder_villager_settler";
    static final int CHECK_TICKS = 20;
    static final double ARRIVE_RADIUS = 5.0, SETTLER_RADIUS = 8.0;

    record Order(UUID recruit, UUID owner, GlobalPos site, String name, long startTick, int villagers) {}
    record Settler(UUID recruit, UUID owner, GlobalPos site, String name, long startTick, Role role, int slot) {}

    private final Map<UUID, Order> orders = new HashMap<>();
    private final Map<UUID, Settler> settlers = new HashMap<>();

    /** Why the recruit cannot be a founder, or null. */
    String check(ServerPlayer p, AbstractRecruitEntity r) {
        if (FounderConfig.ownerOnly() && (r.getOwnerUUID() == null || !r.getOwnerUUID().equals(p.getUUID()))) return "That recruit does not serve you.";
        if (busy(r.getUUID())) return "That recruit is already on a mission.";
        return null;
    }

    boolean busy(UUID id) { return orders.containsKey(id) || settlers.containsKey(id); }

    /** Armed: carries something with an attack damage modifier (swords, axes, bows' melee aside, modded pikes and so on) or a ranged weapon. */
    public static boolean armed(AbstractRecruitEntity r) {
        for (ItemStack st : List.of(r.getMainHandItem(), r.getOffhandItem())) {
            if (st.isEmpty()) continue;
            if (st.getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem) return true;
            ItemAttributeModifiers m = st.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
            if (m.modifiers().stream().anyMatch(e -> e.attribute().is(Attributes.ATTACK_DAMAGE))) return true;
        }
        return false;
    }

    static String siteProblem(ServerLevel level, BlockPos pos) {
        boolean liquid = !level.getFluidState(pos).isEmpty() || !level.getFluidState(pos.below()).isEmpty();
        int clear = 0;
        for (int i = 0; i < 5; i++) { if (level.getBlockState(pos.above(i)).getCollisionShape(level, pos.above(i)).isEmpty()) clear++; else break; }
        boolean solidAbove = !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
        boolean far = FoundingRules.farEnough(pos.getX(), pos.getZ(), CampsData.get(level.getServer()).inDimension(level.dimension().location().toString()), FounderConfig.minSpacing())
                && !GrowingBridge.townNear(level, pos, FounderConfig.minSpacing());
        return FoundingRules.siteProblem(liquid, solidAbove, clear, far);
    }

    /** Sends the founder, and the settlers with it, to the site. Returns an error message for the player, or null when the order stands. */
    public String order(ServerLevel level, ServerPlayer owner, AbstractRecruitEntity founder, List<AbstractRecruitEntity> crew, GlobalPos site, String name) {
        String problem = owner == null ? null : check(owner, founder);
        if (problem != null) return problem;
        if (!site.dimension().equals(level.dimension())) return "The charter's site is in another dimension.";
        String sp = siteProblem(level, site.pos());
        if (sp != null) return sp;
        UUID ownerId = owner == null ? new UUID(0, 0) : owner.getUUID();
        List<AbstractRecruitEntity> chosen = new ArrayList<>();
        for (AbstractRecruitEntity s : crew) {
            if (chosen.size() >= FounderConfig.maxSettlers() || s == founder || busy(s.getUUID())) continue;
            chosen.add(s);
        }
        int villagers = 0;
        long now = level.getGameTime();
        int slot = 0;
        for (AbstractRecruitEntity s : chosen) {
            Role role = FoundingRules.settlerRole(armed(s));
            if (role == Role.VILLAGER) villagers++;
            Settler st = new Settler(s.getUUID(), ownerId, site, name, now, role, slot++);
            settlers.put(s.getUUID(), st);
            CompoundTag t = tag(site, name, ownerId, now);
            t.putInt("role", role.ordinal());
            t.putInt("slot", st.slot());
            s.getPersistentData().put(TAG_SETTLER, t);
            walk(s, site.pos().offset(3 + slot % 3, 0, 1 + slot / 3));
        }
        Order o = new Order(founder.getUUID(), ownerId, site, name, now, villagers);
        orders.put(founder.getUUID(), o);
        CompoundTag t = tag(site, name, ownerId, now);
        t.putInt("villagers", villagers);
        founder.getPersistentData().put(TAG, t);
        walk(founder, site.pos());
        FounderVillagerMod.LOG.info("founder {} sent to {} for camp '{}' with {} settler(s) ({} to become villagers)", founder.getUUID(), site.pos().toShortString(), name, chosen.size(), villagers);
        return null;
    }

    private static CompoundTag tag(GlobalPos site, String name, UUID owner, long start) {
        CompoundTag t = new CompoundTag();
        t.putLong("pos", site.pos().asLong());
        t.putString("dim", site.dimension().location().toString());
        t.putString("name", name);
        t.putUUID("owner", owner);
        t.putLong("start", start);
        return t;
    }

    private static GlobalPos sitePos(CompoundTag t) {
        ResourceKey<net.minecraft.world.level.Level> dim = ResourceKey.create(Registries.DIMENSION, net.minecraft.resources.ResourceLocation.parse(t.getString("dim")));
        return GlobalPos.of(dim, BlockPos.of(t.getLong("pos")));
    }

    private static void walk(AbstractRecruitEntity r, BlockPos to) {
        r.clearTarget();
        r.setHoldPos(new Vec3(to.getX() + 0.5, to.getY(), to.getZ() + 0.5));
        r.setFollowState(3);
        r.setShouldMount(false);
    }

    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof AbstractRecruitEntity r)) return;
        if (r.getPersistentData().contains(TAG)) {
            CompoundTag t = r.getPersistentData().getCompound(TAG);
            orders.put(r.getUUID(), new Order(r.getUUID(), t.getUUID("owner"), sitePos(t), t.getString("name"), t.getLong("start"), t.getInt("villagers")));
        }
        if (r.getPersistentData().contains(TAG_SETTLER)) {
            CompoundTag t = r.getPersistentData().getCompound(TAG_SETTLER);
            settlers.put(r.getUUID(), new Settler(r.getUUID(), t.getUUID("owner"), sitePos(t), t.getString("name"), t.getLong("start"),
                    Role.values()[Math.floorMod(t.getInt("role"), Role.values().length)], t.getInt("slot")));
        }
    }

    @SubscribeEvent
    public void onTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if ((orders.isEmpty() && settlers.isEmpty()) || server.getTickCount() % CHECK_TICKS != 0) return;
        for (Iterator<Order> it = orders.values().iterator(); it.hasNext(); ) {
            Order o = it.next();
            ServerLevel level = server.getLevel(o.site().dimension());
            if (level == null) continue;
            Entity ent = level.getEntity(o.recruit());
            if (!(ent instanceof AbstractRecruitEntity r) || !r.isAlive()) {
                if (ent != null || level.getGameTime() - o.startTick() > FounderConfig.timeoutSeconds() * 20L) { it.remove(); if (ent != null) ent.getPersistentData().remove(TAG); }
                continue;
            }
            BlockPos site = o.site().pos();
            Progress p = FoundingRules.progress(r.getX() - (site.getX() + 0.5), r.getZ() - (site.getZ() + 0.5), level.getGameTime() - o.startTick(),
                    ARRIVE_RADIUS, FounderConfig.timeoutSeconds() * 20L);
            if (p == Progress.WALKING) {
                if (r.getFollowState() != 3) walk(r, site);
                continue;
            }
            it.remove();
            r.getPersistentData().remove(TAG);
            ServerPlayer owner = server.getPlayerList().getPlayer(o.owner());
            if (p == Progress.TIMED_OUT) { tell(owner, "Your founder gave up before reaching the site."); continue; }
            found(level, r, o, owner);
        }
        for (Iterator<Settler> it = settlers.values().iterator(); it.hasNext(); ) {
            Settler s = it.next();
            ServerLevel level = server.getLevel(s.site().dimension());
            if (level == null) continue;
            Entity ent = level.getEntity(s.recruit());
            long age = level.getGameTime() - s.startTick();
            if (!(ent instanceof AbstractRecruitEntity r) || !r.isAlive()) {
                if (ent != null || age > FounderConfig.timeoutSeconds() * 20L) { it.remove(); if (ent != null) ent.getPersistentData().remove(TAG_SETTLER); }
                continue;
            }
            CampsData.Camp camp = CampsData.get(server).near(level.dimension().location().toString(), s.site().pos(), 12);
            boolean arrived = Math.hypot(r.getX() - s.site().pos().getX(), r.getZ() - s.site().pos().getZ()) <= SETTLER_RADIUS;
            if (camp != null && arrived) {
                it.remove();
                r.getPersistentData().remove(TAG_SETTLER);
                settle(level, r, s, camp, server.getPlayerList().getPlayer(s.owner()));
            } else if (age > FounderConfig.timeoutSeconds() * 20L) {
                it.remove();
                r.getPersistentData().remove(TAG_SETTLER);
                tell(server.getPlayerList().getPlayer(s.owner()), "A settler gave up before the camp was ready.");
            }
        }
    }

    private static void found(ServerLevel level, AbstractRecruitEntity r, Order o, ServerPlayer owner) {
        BlockPos site = o.site().pos();
        String sp = siteProblem(level, site);
        if (sp != null && !sp.contains("close")) { tell(owner, "The founder could not camp at the site: " + sp); return; }
        int beds = FoundingRules.bedsFor(o.villagers());
        Camp.place(level, site, beds);
        String townId = GrowingBridge.register(level, site, o.owner());
        CampsData.get(level.getServer()).add(level.dimension().location().toString(), site, o.name(), townId);
        // the founder stays a recruit and holds the camp: counted as the first guard, with the beds built for the settlers
        GrowingBridge.addResidents(level.getServer(), townId, 0, 1, beds);
        r.setHoldPos(new Vec3(site.getX() + 0.5, site.getY(), site.getZ() + 0.5));
        r.setFollowState(2);
        FounderVillagerMod.LOG.info("camp '{}' founded at {}{}, {} bed(s)", o.name(), site.toShortString(), townId == null ? "" : " (growing town " + townId + ")", beds);
        tell(owner, o.name() + " is founded at " + site.toShortString() + (townId == null ? "." : ", and will grow."));
    }

    private static void settle(ServerLevel level, AbstractRecruitEntity r, Settler s, CampsData.Camp camp, ServerPlayer owner) {
        BlockPos at = new BlockPos(camp.x(), camp.y(), camp.z());
        if (s.role() == Role.GUARD) {
            BlockPos post = at.offset(4 * (s.slot() % 2 == 0 ? 1 : -1), 0, 3 * (1 + s.slot() / 2));
            r.setHoldPos(new Vec3(post.getX() + 0.5, post.getY(), post.getZ() + 0.5));
            r.setFollowState(2);
            GrowingBridge.addResidents(level.getServer(), camp.townId(), 0, 1, 0);
            FounderVillagerMod.LOG.info("settler {} stationed as a guard at {}", r.getUUID(), camp.name());
            tell(owner, (r.hasCustomName() ? r.getCustomName().getString() : "A settler") + " guards " + camp.name() + ".");
            return;
        }
        Villager v = EntityType.VILLAGER.create(level);
        if (v == null) return;
        v.moveTo(r.getX(), r.getY(), r.getZ(), r.getYRot(), 0);
        v.finalizeSpawn(level, level.getCurrentDifficultyAt(r.blockPosition()), MobSpawnType.COMMAND, null);
        v.setVillagerData(v.getVillagerData().setType(VillagerType.byBiome(level.getBiome(r.blockPosition()))));
        v.setCustomName(r.hasCustomName() ? r.getCustomName() : r.getName());
        v.setPersistenceRequired();
        v.getPersistentData().putString("tradewind_founder_villager_town", camp.townId());
        level.addFreshEntity(v);
        r.discard();
        GrowingBridge.addResidents(level.getServer(), camp.townId(), 1, 0, 0);
        FounderVillagerMod.LOG.info("settler became villager {} of {}", v.getUUID(), camp.name());
        tell(owner, v.getName().getString() + " settles in " + camp.name() + " as a villager.");
    }

    private static void tell(ServerPlayer p, String msg) { if (p != null) p.sendSystemMessage(Component.literal(msg)); }

    int active() { return orders.size(); }
    int activeSettlers() { return settlers.size(); }
}
