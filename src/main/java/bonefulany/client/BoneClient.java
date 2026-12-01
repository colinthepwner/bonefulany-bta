package bonefulany.client;

import bonefulany.Bonefulany;
import net.minecraft.client.render.EntityRendererDispatcher;
import net.minecraft.client.render.TileEntityRenderDispatcher;
import net.minecraft.client.render.block.color.BlockColorDispatcher;
import net.minecraft.client.render.block.model.BlockModelDispatcher;
import net.minecraft.client.render.item.model.ItemModelDispatcher;
import net.minecraft.client.render.item.model.ItemModelStandard;
import net.minecraft.client.render.texture.stitcher.TextureRegistry;
import net.minecraft.core.item.Item;
import turniplabs.halplibe.util.ModelEntrypoint;

public class BoneClient implements ModelEntrypoint {
	private static void icon(ItemModelDispatcher d, Item item, String tex) {
		ItemModelStandard m = new ItemModelStandard(item, Bonefulany.MOD_ID);
		m.icon = TextureRegistry.getTexture(Bonefulany.MOD_ID + ":item/" + tex);
		d.addDispatch(m);
	}

	@Override
	public void initItemModels(ItemModelDispatcher d) {
		icon(d, Bonefulany.iron_bone, "iron_bone");
		icon(d, Bonefulany.gold_bone, "gold_bone");
	}

	@Override public void initBlockModels(BlockModelDispatcher d) {}
	@Override public void initEntityModels(EntityRendererDispatcher d) {}
	@Override public void initTileEntityModels(TileEntityRenderDispatcher d) {}
	@Override public void initBlockColors(BlockColorDispatcher d) {}
}
