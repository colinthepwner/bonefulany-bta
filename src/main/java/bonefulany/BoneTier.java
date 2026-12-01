package bonefulany;

import net.minecraft.core.item.Item;
import net.minecraft.core.item.material.ToolMaterial;
import net.minecraft.core.item.tool.ItemTool;
import net.minecraft.core.item.tool.ItemToolSword;

import java.lang.reflect.Field;

public final class BoneTier {
	private BoneTier() {}

	public static final int STICK = 0, BONE = 1, IRON = 2, GOLD = 3;

	private static Field sword_mat;

	public static ToolMaterial mat_of(Item item) {
		if (item instanceof ItemTool tool) return tool.getMaterial();
		if (item instanceof ItemToolSword) {
			try {

				if (sword_mat == null) {
					sword_mat = ItemToolSword.class.getDeclaredField("material");
					sword_mat.setAccessible(true);
				}
				return (ToolMaterial) sword_mat.get(item);
			} catch (Throwable ignored) {
				return null;
			}
		}
		return sniff(item);
	}

	private static final java.util.Map<Class<?>, java.lang.reflect.AccessibleObject> found = new java.util.HashMap<>();
	private static final Object NONE = new Object();

	private static ToolMaterial sniff(Item item) {
		Class<?> k = item.getClass();
		java.lang.reflect.AccessibleObject a = found.get(k);
		if (a == null && !found.containsKey(k)) {
			a = look(k);
			found.put(k, a);
		}
		if (a == null) return null;
		try {
			Object o = a instanceof java.lang.reflect.Method m ? m.invoke(item) : ((Field) a).get(item);
			return o instanceof ToolMaterial tm ? tm : null;
		} catch (Throwable t) {
			return null;
		}
	}

	private static java.lang.reflect.AccessibleObject look(Class<?> k) {
		for (Class<?> c = k; c != null && c != Item.class && c != Object.class; c = c.getSuperclass()) {
			for (java.lang.reflect.Method m : c.getDeclaredMethods())
				if (m.getParameterCount() == 0 && ToolMaterial.class.isAssignableFrom(m.getReturnType())
					&& !java.lang.reflect.Modifier.isStatic(m.getModifiers())) {
					try { m.setAccessible(true); return m; } catch (Throwable ignored) {}
				}
			for (Field f : c.getDeclaredFields())
				if (ToolMaterial.class.isAssignableFrom(f.getType()) && !java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
					try { f.setAccessible(true); return f; } catch (Throwable ignored) {}
				}
		}
		return null;
	}

	public static final java.util.Map<Item, Integer> learned = new java.util.concurrent.ConcurrentHashMap<>();

	public static final java.util.Set<Item> sticks = java.util.concurrent.ConcurrentHashMap.newKeySet();
	public static final java.util.Map<Item, java.util.Set<Item>> handles = new java.util.concurrent.ConcurrentHashMap<>();
	public static volatile int gen = 0;

	public static final java.util.Set<Item> crafted = java.util.concurrent.ConcurrentHashMap.newKeySet();
	public static volatile boolean recipes_done = false;

	public static boolean is_stick(Item i) {
		return i == net.minecraft.core.item.Items.STICK || sticks.contains(i);
	}

	public static int of(Item item) {
		if (item == null) return STICK;
		ToolMaterial m = mat_of(item);
		if (m != null) return of(m);
		return learned.getOrDefault(item, STICK);
	}

	public static boolean toolish(Item item) {
		return item != null && item.getItemStackLimit(new net.minecraft.core.item.ItemStack(item, 1)) == 1 && item.getMaxDamage() > 0;
	}

	public static int of(ToolMaterial m) {
		if (m == null) return STICK;
		if (m == ToolMaterial.gold) return IRON;
		int lvl = m.getMiningLevel(), dur = m.getDurability();
		if (lvl >= 3 || dur >= 1000) return GOLD;
		if (lvl >= 2 || dur >= 250) return IRON;
		if (lvl >= 1 || dur >= 100) return BONE;
		return STICK;
	}
}
