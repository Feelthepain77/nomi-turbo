package com.nomiturbo.mixin.early;

import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraftforge.oredict.OreDictionary;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;
import java.util.Map;

@Mixin(value = OreDictionary.class, remap = false)
public interface OreDictionaryAccessor {

    @Accessor("idToName")
    static List<String> getIdToName() {
        throw new AssertionError();
    }

    @Accessor("nameToId")
    static Map<String, Integer> getNameToId() {
        throw new AssertionError();
    }

    @Accessor("idToStack")
    static List<NonNullList<ItemStack>> getIdToStack() {
        throw new AssertionError();
    }

    @Accessor("idToStackUn")
    static List<NonNullList<ItemStack>> getIdToStackUn() {
        throw new AssertionError();
    }

    @Accessor("stackToId")
    static Map<Integer, List<Integer>> getStackToId() {
        throw new AssertionError();
    }
}
