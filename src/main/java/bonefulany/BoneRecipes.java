package bonefulany;

import net.minecraft.core.block.Blocks;
import net.minecraft.core.data.registry.Registries;
import net.minecraft.core.data.registry.recipe.RecipeEntryBase;
import net.minecraft.core.data.registry.recipe.RecipeGroup;
import net.minecraft.core.data.registry.recipe.RecipeNamespace;
import net.minecraft.core.data.registry.recipe.RecipeSymbol;
import net.minecraft.core.data.registry.recipe.entry.RecipeEntryCraftingShaped;
import net.minecraft.core.item.Item;
import net.minecraft.core.item.ItemStack;
import net.minecraft.core.item.Items;
import turniplabs.halplibe.helper.RecipeBuilder;
import turniplabs.halplibe.util.RecipeEntrypoint;

import java.util.ArrayList;
import java.util.List;

public final class BoneRecipes implements RecipeEntrypoint {

	private record Hit(RecipeGroup<RecipeEntryBase<?, ?, ?>> group, String key, RecipeEntryCraftingShaped entry, int tier) {}

	@Override
	public void initNamespaces() {
		RecipeBuilder.initNameSpace(Bonefulany.MOD_ID);
	}

	@Override
	public void onRecipesReady() {
		RecipeBuilder.Shapeless(Bonefulany.MOD_ID).addInput(Items.BONE).addInput(Items.INGOT_IRON)
			.create("iron_bone", new ItemStack(Bonefulany.iron_bone, 1));
		RecipeBuilder.Shapeless(Bonefulany.MOD_ID).addInput(Items.BONE).addInput(Items.INGOT_GOLD)
			.create("gold_bone", new ItemStack(Bonefulany.gold_bone, 1));

		rewrite(true);
	}

	public static void late() {
		rewrite(false);
		BoneTier.recipes_done = true;
	}

	private static void rewrite(boolean first) {
		List<Hit> hits = new ArrayList<>();
		List<RecipeEntryCraftingShaped> all_shaped = new ArrayList<>();
		List<Cand> every = new ArrayList<>();
		new BoneRecipes().collect(hits, all_shaped, every);

		int swapped = 0, variants = 0, blocked = 0;
		for (Hit h : hits) {

			h.group.unregister(h.key);
			int made = 0;
			for (int t = h.tier; t <= BoneTier.GOLD; t++) {
				Item bone = Bonefulany.bone_for(t);
				if (bone == null) continue;
				RecipeEntryCraftingShaped nu = swap(h.entry, bone);

				if (taken(nu, all_shaped, h.entry)) { blocked++; continue; }
				h.group.register(made == 0 ? h.key : h.key + "_bone" + t, nu);
				all_shaped.add(nu);
				made++;
			}
			if (made == 0) {

				h.group.register(h.key, h.entry);
			} else {
				BoneTier.crafted.add(h.entry.getOutput().getItem());
				swapped++;
				variants += made;
			}
		}

		if (Bonefulany.leather_workbench) {
			int wb = leather_workbench(every);
			if (wb > 0) Bonefulany.LOGGER.info("Leathered {} workbench recipes.", wb);
		}

		try {
			Registries.RECIPES.invalidateCaches();
			if (Registries.RECIPES_LOCAL_COPY != null && Registries.RECIPES_LOCAL_COPY != Registries.RECIPES)
				Registries.RECIPES_LOCAL_COPY.invalidateCaches();
		} catch (Throwable t) {
			Bonefulany.LOGGER.warn("couldnt invalidate recipe cache, bone recipes might not craft", t);
		}

		if (first || swapped > 0)
			Bonefulany.LOGGER.info("Boned {} tool recipes ({} variants, {} skipped cuz the grid was taken){}.", swapped, variants, blocked, first ? "" : " from late mods");
	}

	private record Cand(RecipeGroup<RecipeEntryBase<?, ?, ?>> group, String key, RecipeEntryCraftingShaped entry, Item out) {}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private void collect(List<Hit> hits, List<RecipeEntryCraftingShaped> all_shaped, List<Cand> every) {
		List<Cand> cands = new ArrayList<>();
		for (String ns_key : Registries.RECIPES.keySet()) {
			RecipeNamespace ns = Registries.RECIPES.getItem(ns_key);
			if (ns == null) continue;
			for (String g_key : ns.keySet()) {
				RecipeGroup group = ns.getItem(g_key);
				if (group == null) continue;
				for (Object k : group.keySet()) {
					String key = (String) k;
					Object e = group.getItem(key);
					if (!(e instanceof RecipeEntryCraftingShaped shaped)) continue;
					all_shaped.add(shaped);
					ItemStack out = shaped.getOutput();
					if (out == null || out.getItem() == null) continue;
					cands.add(new Cand(group, key, shaped, out.getItem()));
				}
			}
		}
		every.addAll(cands);
		find_sticks(all_shaped);
		cands.removeIf(c -> !has_stick(c.entry));
		for (Cand c : cands) note_handles(c);
		learn(cands, all_shaped);
		for (Cand c : cands) {
			int tier = BoneTier.of(c.out);
			if (tier != BoneTier.STICK) hits.add(new Hit(c.group, c.key, c.entry, tier));
		}
	}

	private static void learn(List<Cand> cands, List<RecipeEntryCraftingShaped> all_shaped) {
		java.util.Map<Integer, Integer> by_ing = new java.util.HashMap<>();
		for (RecipeEntryCraftingShaped r : all_shaped) {
			ItemStack o = r.getOutput();
			if (o == null || o.getItem() == null || BoneTier.mat_of(o.getItem()) == null) continue;
			int t = BoneTier.of(o.getItem());
			for (int id : heads(r)) by_ing.merge(id, t, Math::max);
		}
		for (Cand c : cands) {
			if (BoneTier.mat_of(c.out) != null || !BoneTier.toolish(c.out)) continue;

			java.util.Set<Integer> hs = heads(c.entry);
			int t = hs.isEmpty() ? BoneTier.STICK : BoneTier.GOLD;
			for (int id : hs) t = Math.min(t, by_ing.getOrDefault(id, BoneTier.STICK));
			if (t == BoneTier.STICK || BoneTier.learned.getOrDefault(c.out, BoneTier.STICK) >= t) continue;
			BoneTier.learned.put(c.out, t);
			BoneTier.gen++;
			Bonefulany.LOGGER.info("No tool material on {}, tiering it by recipe: {}.", c.out.getKey(), t);
		}
	}

	private static void find_sticks(List<RecipeEntryCraftingShaped> all) {
		java.util.Set<Item> maybe = new java.util.HashSet<>();
		for (RecipeEntryCraftingShaped r : all) {
			ItemStack o = r.getOutput();
			if (o == null || o.getItem() == null || o.stackSize < 2 || o.itemID < Blocks.blocksList.length) continue;
			if (r.recipeWidth != 1 || r.recipeHeight != 2) continue;
			RecipeSymbol[] in = r.getInput();
			if (in == null || in.length != 2 || in[0] == null || in[1] == null || !same_slot(in[0], in[1])) continue;
			maybe.add(o.getItem());
		}
		maybe.remove(Items.STICK);
		if (maybe.isEmpty()) return;
		for (RecipeEntryCraftingShaped r : all) {
			ItemStack o = r.getOutput();
			if (o == null || o.getItem() == null) continue;
			if (BoneTier.mat_of(o.getItem()) == null && !BoneTier.toolish(o.getItem())) continue;
			for (RecipeSymbol sym : r.getInput()) {
				if (sym == null) continue;
				try {
					for (ItemStack st : sym.resolve())
						if (st != null && maybe.contains(st.getItem()) && BoneTier.sticks.add(st.getItem()))
							Bonefulany.LOGGER.info("{} looks like a stick, boning tools made with it too.", st.getItem().getKey());
				} catch (Throwable ignored) {}
			}
		}
	}

	private static void note_handles(Cand c) {
		for (RecipeSymbol sym : c.entry.getInput()) {
			if (!is_stick(sym)) continue;
			try {
				for (ItemStack st : sym.resolve())
					if (st != null && st.getItem() != Items.STICK
						&& BoneTier.handles.computeIfAbsent(c.out, k -> java.util.concurrent.ConcurrentHashMap.newKeySet()).add(st.getItem()))
						BoneTier.gen++;
			} catch (Throwable ignored) {}
		}
	}

	private static boolean is_bone(Item i) {
		return i == Items.BONE || i == Bonefulany.iron_bone || i == Bonefulany.gold_bone;
	}

	private static java.util.Set<Integer> heads(RecipeEntryCraftingShaped r) {
		java.util.Set<Integer> ids = new java.util.HashSet<>();
		RecipeSymbol[] in = r.getInput();
		if (in == null) return ids;
		for (RecipeSymbol s : in) {
			if (s == null || is_stick(s)) continue;
			try {
				for (ItemStack st : s.resolve())
					if (st != null && !is_bone(st.getItem())) ids.add(st.itemID);
			} catch (Throwable ignored) {}
		}
		return ids;
	}

	private static boolean is_stick(RecipeSymbol s) {
		if (s == null) return false;
		try {
			List<ItemStack> res = s.resolve();
			if (res == null || res.isEmpty()) return false;
			for (ItemStack st : res) if (st == null || st.getItem() != Items.STICK) return false;
			return true;
		} catch (Throwable t) {
			ItemStack st = s.getStack();
			return st != null && BoneTier.is_stick(st.getItem());
		}
	}

	private static boolean has_stick(RecipeEntryCraftingShaped r) {
		RecipeSymbol[] in = r.getInput();
		if (in == null) return false;
		for (RecipeSymbol s : in) if (is_stick(s)) return true;
		return false;
	}

	private static RecipeEntryCraftingShaped swap(RecipeEntryCraftingShaped r, Item bone) {
		RecipeSymbol[] in = r.getInput();
		RecipeSymbol[] out = new RecipeSymbol[in.length];
		for (int i = 0; i < in.length; i++) {
			RecipeSymbol s = in[i];
			out[i] = is_stick(s) ? new RecipeSymbol(s.getSymbol(), new ItemStack(bone, 1)) : s;
		}
		RecipeEntryCraftingShaped nu = new RecipeEntryCraftingShaped(r.recipeWidth, r.recipeHeight, out, r.getOutput().copy());
		nu.consumeContainerItem = r.consumeContainerItem;
		nu.allowMirrored = r.allowMirrored;
		return nu;
	}

	private static boolean taken(RecipeEntryCraftingShaped nu, List<RecipeEntryCraftingShaped> all, RecipeEntryCraftingShaped skip) {
		RecipeSymbol[] a = nu.getInput();
		for (RecipeEntryCraftingShaped o : all) {
			if (o == skip || o.recipeWidth != nu.recipeWidth || o.recipeHeight != nu.recipeHeight) continue;
			RecipeSymbol[] b = o.getInput();
			if (b == null || b.length != a.length) continue;
			boolean same = true;
			for (int i = 0; i < a.length && same; i++) same = same_slot(a[i], b[i]);
			if (same) return true;
		}
		return false;
	}

	private static boolean same_slot(RecipeSymbol x, RecipeSymbol y) {
		if (x == null || y == null) return x == y;
		try {
			List<ItemStack> rx = x.resolve(), ry = y.resolve();
			if (rx.size() != ry.size()) return false;
			for (int i = 0; i < rx.size(); i++) {
				ItemStack p = rx.get(i), q = ry.get(i);
				if (p.itemID != q.itemID || p.getMetadata() != q.getMetadata()) return false;
			}
			return true;
		} catch (Throwable t) {
			return x.equals(y);
		}
	}

	private static int leather_workbench(List<Cand> all) {
		int n = 0;
		for (Cand c : all) {
			if (!is_workbench(c.out) || c.entry.recipeWidth != 2 || c.entry.recipeHeight != 2) continue;
			RecipeSymbol[] in = c.entry.getInput();
			if (in == null || in.length != 4 || in[0] == null) continue;
			boolean same = true;
			for (int i = 1; i < 4 && same; i++) same = same_slot(in[0], in[i]);
			if (!same || is_leather(in[0])) continue;
			RecipeSymbol l = new RecipeSymbol('L', new ItemStack(Items.LEATHER, 1));
			RecipeEntryCraftingShaped nu = new RecipeEntryCraftingShaped(2, 2, new RecipeSymbol[]{l, l, in[2], in[3]}, c.entry.getOutput().copy());
			nu.consumeContainerItem = c.entry.consumeContainerItem;
			c.group.unregister(c.key);
			c.group.register(c.key, nu);
			n++;
		}
		return n;
	}

	private static boolean is_workbench(Item it) {
		if (it == null || it.id >= Blocks.blocksList.length) return false;
		net.minecraft.core.block.Block<?> b = Blocks.blocksList[it.id];
		return b != null && net.minecraft.core.block.Block.hasLogicClass(b, net.minecraft.core.block.BlockLogicWorkbench.class);
	}

	private static boolean is_leather(RecipeSymbol s) {
		try { for (ItemStack st : s.resolve()) if (st.getItem() == Items.LEATHER) return true; } catch (Throwable ignored) {}
		return false;
	}
}
