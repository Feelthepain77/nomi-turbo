package com.nomiturbo.cache;

import com.nomiturbo.NomiTurboMod;
import com.nomiturbo.mixin.early.OreDictionaryAccessor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class OreDictCache {

    private static final int MAGIC = 0x4F524544; // "ORED"
    private static final int VERSION = 1;
    private static final String FILE_NAME = "oredict.bin";

    private static boolean hydratedFromCache = false;

    private OreDictCache() {}

    public static boolean needsDump() {
        return !hydratedFromCache;
    }

    public static boolean tryHydrate() {
        File file = CacheManager.getCacheFile(FILE_NAME);
        if (!CacheManager.isCacheValid(file)) return false;

        long t0 = System.nanoTime();
        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(file), 65536))) {
            if (dis.readInt() != MAGIC || dis.readInt() != VERSION) return false;

            int oreCount = dis.readInt();
            List<String> idToName = OreDictionaryAccessor.getIdToName();
            Map<String, Integer> nameToId = OreDictionaryAccessor.getNameToId();
            List<NonNullList<ItemStack>> idToStack = OreDictionaryAccessor.getIdToStack();
            List<NonNullList<ItemStack>> idToStackUn = OreDictionaryAccessor.getIdToStackUn();
            Map<Integer, List<Integer>> stackToId = OreDictionaryAccessor.getStackToId();

            int hydratedStacks = 0;
            for (int i = 0; i < oreCount; i++) {
                String oreName = dis.readUTF();
                int stackCount = dis.readInt();

                Integer existingId = nameToId.get(oreName);
                int oreId;
                if (existingId != null) {
                    oreId = existingId;
                } else {
                    oreId = idToName.size();
                    idToName.add(oreName);
                    nameToId.put(oreName, oreId);
                    NonNullList<ItemStack> list = NonNullList.create();
                    idToStack.add(list);
                    idToStackUn.add(list);
                }

                NonNullList<ItemStack> oreStacks = idToStack.get(oreId);
                for (int s = 0; s < stackCount; s++) {
                    String regName = dis.readUTF();
                    int meta = dis.readInt();
                    boolean hasNbt = dis.readBoolean();
                    NBTTagCompound tag = hasNbt ? CompressedStreamTools.read(dis) : null;

                    Item item = Item.REGISTRY.getObject(new ResourceLocation(regName));
                    if (item == null) continue;

                    ItemStack stack = new ItemStack(item, 1, meta);
                    if (tag != null) stack.setTagCompound(tag);

                    int itemId = Item.REGISTRY.getIDForObject(item);
                    int hash = itemId | ((meta + 1) << 16);
                    List<Integer> ids = stackToId.computeIfAbsent(hash, k -> new ArrayList<>(4));
                    if (!ids.contains(oreId)) {
                        ids.add(oreId);
                        oreStacks.add(stack);
                        hydratedStacks++;
                    }
                }
            }

            hydratedFromCache = true;
            long ms = (System.nanoTime() - t0) / 1_000_000L;
            NomiTurboMod.LOG.info("Hydrated OreDictionary from binary cache ({} ores, {} stacks) in {} ms",
                oreCount, hydratedStacks, ms);
            return true;
        } catch (Throwable t) {
            NomiTurboMod.LOG.warn("Failed to hydrate OreDict cache, falling back: {}", t.toString());
            return false;
        }
    }

    public static void dumpCurrentOreDict() {
        File file = CacheManager.getCacheFile(FILE_NAME);
        File tmp = new File(file.getAbsolutePath() + ".tmp");
        long t0 = System.nanoTime();

        try (DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(tmp), 65536))) {
            List<String> idToName = OreDictionaryAccessor.getIdToName();
            List<NonNullList<ItemStack>> idToStack = OreDictionaryAccessor.getIdToStack();

            dos.writeInt(MAGIC);
            dos.writeInt(VERSION);
            dos.writeInt(idToName.size());

            for (int i = 0; i < idToName.size(); i++) {
                dos.writeUTF(idToName.get(i));
                NonNullList<ItemStack> stacks = idToStack.get(i);
                List<ItemStack> valid = new ArrayList<>(stacks.size());
                for (ItemStack st : stacks) {
                    if (!st.isEmpty() && Item.REGISTRY.getNameForObject(st.getItem()) != null) {
                        valid.add(st);
                    }
                }
                dos.writeInt(valid.size());
                for (ItemStack st : valid) {
                    ResourceLocation rl = Item.REGISTRY.getNameForObject(st.getItem());
                    dos.writeUTF(rl.toString());
                    dos.writeInt(st.getMetadata());
                    NBTTagCompound tag = st.getTagCompound();
                    dos.writeBoolean(tag != null);
                    if (tag != null) CompressedStreamTools.write(tag, dos);
                }
            }
            dos.flush();
        } catch (IOException e) {
            NomiTurboMod.LOG.warn("Failed to dump OreDict cache: {}", e.toString());
            return;
        }

        if (file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
        if (tmp.renameTo(file)) {
            long ms = (System.nanoTime() - t0) / 1_000_000L;
            NomiTurboMod.LOG.info("Dumped OreDictionary binary cache ({} bytes) in {} ms", file.length(), ms);
        }
    }
}
