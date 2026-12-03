package bonefulany;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.block.Blocks;
import net.minecraft.core.item.Item;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import turniplabs.halplibe.helper.ItemBuilder;
import turniplabs.halplibe.helper.creativeInventory.CreativeInventoryPlacement;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class Bonefulany implements ModInitializer {
	public static final String MOD_ID = "bonefulany";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Item iron_bone, gold_bone;

	public static Item bone_for(int tier) {
		return switch (tier) {
			case BoneTier.BONE -> net.minecraft.core.item.Items.BONE;
			case BoneTier.IRON -> iron_bone;
			case BoneTier.GOLD -> gold_bone;
			default -> null;
		};
	}

	@Override
	public void onInitialize() {
		Properties cfg = load_cfg();
		int iron_id = free_id(clamp_id(cfg.getProperty("ironBoneId", "32700"), 32700), -1);
		int gold_id = free_id(clamp_id(cfg.getProperty("goldBoneId", "32701"), 32701), iron_id);

		iron_bone = new ItemBuilder(MOD_ID).setStackSize(64)
			.setCreativeInventoryPlacement(new CreativeInventoryPlacement.After(() -> net.minecraft.core.item.Items.BONE))
			.build(new BoneItem("iron_bone", "Iron Bone", iron_id));
		gold_bone = new ItemBuilder(MOD_ID).setStackSize(64)
			.setCreativeInventoryPlacement(new CreativeInventoryPlacement.After(() -> net.minecraft.core.item.Items.BONE))
			.build(new BoneItem("gold_bone", "Gold Bone", gold_id));
	}

	private static int clamp_id(String s, int dflt) {
		int id;
		try { id = Integer.parseInt(s.trim()); } catch (Exception e) { id = dflt; }
		if (id < Blocks.blocksList.length || id >= Item.itemsList.length) id = dflt;
		return id;
	}

	private static int free_id(int id, int skip) {
		for (int i = id; i >= Blocks.blocksList.length; i--)
			if (i != skip && Item.itemsList[i] == null) {
				if (i != id) LOGGER.warn("Item id {} is taken, using {} instead. Set it in config/bonefulany.properties.", id, i);
				return i;
			}
		return id;
	}

	private static Properties load_cfg() {
		Properties p = new Properties();
		Path f = FabricLoader.getInstance().getConfigDir().resolve("bonefulany.properties");
		try {
			if (Files.exists(f)) {
				try (InputStream in = Files.newInputStream(f)) { p.load(in); }
			} else {
				p.setProperty("ironBoneId", "32700");
				p.setProperty("goldBoneId", "32701");
				p.setProperty("leatherWorkbench", "true");
				Files.createDirectories(f.getParent());
				try (OutputStream out = Files.newOutputStream(f)) { p.store(out, "Bonefulany item ids. Change if they clash."); }
			}
		} catch (Exception e) {
			LOGGER.warn("couldnt read/write config, using defaults", e);
		}
		leather_workbench = leather_build() && Boolean.parseBoolean(p.getProperty("leatherWorkbench", "true"));
		return p;
	}

	public static boolean leather_workbench = false;

	private static boolean leather_build() {
		return FabricLoader.getInstance().getModContainer(MOD_ID)
			.map(m -> m.getMetadata().getCustomValue("bonefulany:leather"))
			.map(v -> v.getAsBoolean()).orElse(false);
	}
}
