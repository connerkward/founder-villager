package io.github.connerkward.foundervillager;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

/** The camps this mod has founded (dimension and block), for the spacing rule. Overworld save data. */
public final class CampsData extends SavedData {
    public static final String NAME = "foundervillager_camps";
    static final SavedData.Factory<CampsData> FACTORY = new SavedData.Factory<>(CampsData::new, CampsData::load, null);

    public record Camp(String dim, int x, int y, int z, String name, String townId) {}

    public final List<Camp> camps = new ArrayList<>();

    public static CampsData get(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME); }

    List<int[]> inDimension(String dim) {
        List<int[]> out = new ArrayList<>();
        for (Camp c : camps) if (c.dim().equals(dim)) out.add(new int[] {c.x(), c.z()});
        return out;
    }

    void add(String dim, BlockPos pos, String name, String townId) { camps.add(new Camp(dim, pos.getX(), pos.getY(), pos.getZ(), name, townId == null ? "" : townId)); setDirty(); }

    /** The camp within {@code r} blocks (horizontal) of the position in the dimension, or null. */
    Camp near(String dim, BlockPos pos, int r) {
        for (Camp c : camps) if (c.dim().equals(dim) && Math.hypot(c.x() - pos.getX(), c.z() - pos.getZ()) <= r) return c;
        return null;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag l = new ListTag();
        for (Camp c : camps) {
            CompoundTag t = new CompoundTag();
            t.putString("dim", c.dim()); t.putIntArray("pos", new int[] {c.x(), c.y(), c.z()}); t.putString("name", c.name()); t.putString("town", c.townId());
            l.add(t);
        }
        tag.put("camps", l);
        return tag;
    }

    static CampsData load(CompoundTag tag, HolderLookup.Provider registries) {
        CampsData d = new CampsData();
        for (Tag raw : tag.getList("camps", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            int[] p = t.getIntArray("pos");
            if (p.length == 3) d.camps.add(new Camp(t.getString("dim"), p[0], p[1], p[2], t.getString("name"), t.getString("town")));
        }
        return d;
    }
}
