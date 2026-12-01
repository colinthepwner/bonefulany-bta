package bonefulany;

import net.minecraft.core.item.Item;
import net.minecraft.core.item.ItemStack;

public class BoneItem extends Item {
	private final String name;

	public BoneItem(String key, String name, int id) {
		super(key, Bonefulany.MOD_ID + ":item/" + key, id);
		this.name = name;
	}

	@Override
	public String getTranslatedName(ItemStack stack) {
		return name;
	}
}
