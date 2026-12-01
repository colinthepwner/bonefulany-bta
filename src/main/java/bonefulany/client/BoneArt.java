package bonefulany.client;

import bonefulany.BoneTier;
import bonefulany.Bonefulany;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.item.model.ItemModel;
import net.minecraft.client.render.item.model.ItemModelDispatcher;
import net.minecraft.client.render.texture.stitcher.IconCoordinate;
import net.minecraft.client.render.texturepack.ManifestFallback;
import net.minecraft.client.render.texturepack.TexturePack;
import net.minecraft.client.render.texturepack.TexturePackList;
import net.minecraft.core.item.Item;
import net.minecraft.core.item.ItemStack;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class BoneArt extends TexturePack {
	private static final BoneArt inst = new BoneArt();
	private static boolean armed = false;
	private static int seen_gen = 0;
	private static final java.util.Set<Item> drawn = java.util.concurrent.ConcurrentHashMap.newKeySet();

	private final Map<String, byte[]> files = new HashMap<>();

	private static final String[] BONE_TEX = {
		null,
		"/assets/minecraft/textures/item/bone.png",
		"/assets/" + Bonefulany.MOD_ID + "/textures/item/iron_bone.png",
		"/assets/" + Bonefulany.MOD_ID + "/textures/item/gold_bone.png",
	};

	private static final int[] STICK_FALLBACK = {0xFF281E0B, 0xFF493615, 0xFF684E1E, 0xFF896727};

	private static final int BONE_X = 2, BONE_Y = 13;

	private BoneArt() {
		packId = Bonefulany.MOD_ID + ":boned";
		fileName = Bonefulany.MOD_ID + "-boned";

		manifest = new ManifestFallback("Bonefulany (generated)", "Bone handles for every tool.", "Generated at load time.", 1);
	}

	public static void arm() {
		try {
			Minecraft mc = Minecraft.getMinecraft();
			if (mc == null || mc.texturePackList == null) return;
			List<TexturePack> sel = mc.texturePackList.selectedPacks;
			sel.remove(inst);
			armed = false;
			inst.rebuild(mc.texturePackList);
			sel.add(inst);
			armed = true;
		} catch (Throwable t) {
			Bonefulany.LOGGER.error("couldnt bone the tool textures", t);
		}
	}

	public static void restitch_if_stale() {
		boolean extra = false;
		for (Item i : drawn) if (!BoneTier.crafted.contains(i)) { extra = true; break; }
		if (seen_gen == BoneTier.gen && !extra) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc == null || mc.textureManager == null) return;
		Bonefulany.LOGGER.info("Re-stitching, recipes taught us new tools or sticks.");
		mc.textureManager.refreshTexturesAndDisplayErrors();
	}

	public static void disarm() {
		armed = false;
	}

	private void rebuild(TexturePackList list) {
		files.clear();
		seen_gen = BoneTier.gen;
		long start = System.currentTimeMillis();
		int[] stick = stick_tones(list);
		BufferedImage stick_img = read(list, "/assets/minecraft/textures/item/stick.png");
		drawn.clear();
		ItemModelDispatcher disp = ItemModelDispatcher.getInstance();
		BufferedImage[] bones = new BufferedImage[BONE_TEX.length];
		for (int t = 1; t < bones.length; t++) bones[t] = read(list, BONE_TEX[t]);
		int done = 0;
		Map<Class<?>, boolean[]> masks = new HashMap<>();
		List<Object[]> later = new java.util.ArrayList<>();
		for (Item item : Item.itemsList) {
			if (item == null) continue;
			int tier = BoneTier.of(item);
			if (tier == BoneTier.STICK) continue;

			if (BoneTier.recipes_done && !BoneTier.crafted.contains(item)) continue;
			try {
				String path = path_of(disp, item);
				if (path == null || files.containsKey(path)) continue;
				BufferedImage src = read(list, path);
				if (src == null) continue;
				if (bones[tier] == null) continue;
				boolean[][] m = new boolean[1][];
				BufferedImage out = paint(src, tones_for(list, disp, item, stick), bones[tier], m);
				if (out == null) { later.add(new Object[]{path, src, tier, item.getClass(), item}); continue; }
				masks.putIfAbsent(item.getClass(), m[0]);
				put(path, out);
				drawn.add(item);
				done++;
			} catch (Throwable t) {
				Bonefulany.LOGGER.debug("skipped art for {}", item.getKey(), t);
			}
		}

		for (Object[] o : later) {
			boolean[] m = masks.get((Class<?>) o[3]);
			try {
				BufferedImage src = (BufferedImage) o[1], bone = bones[(Integer) o[2]];
				BufferedImage out = stick_img == null ? null : paint_like(src, m, stick_img, bone);
				if (out != null) { put((String) o[0], out); drawn.add((Item) o[4]); done++; }
			} catch (Throwable t) {
				Bonefulany.LOGGER.debug("skipped art for {}", o[0], t);
			}
		}
		Bonefulany.LOGGER.info("Boned {} tool textures in {} ms.", done, System.currentTimeMillis() - start);
	}

	private void put(String path, BufferedImage img) throws java.io.IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream(512);
		ImageIO.write(img, "png", bytes);
		files.put(path, bytes.toByteArray());
	}

	private static int[] tones_for(TexturePackList list, ItemModelDispatcher disp, Item item, int[] stick) {
		java.util.Set<Item> hs = BoneTier.handles.get(item);
		if (hs == null || hs.isEmpty()) return stick;
		java.util.LinkedHashSet<Integer> all = new java.util.LinkedHashSet<>();
		for (int c : stick) all.add(c);
		for (Item h : hs) {
			String p = path_of(disp, h);
			BufferedImage img = p == null ? null : read(list, p);
			if (img == null) continue;
			for (int y = 0; y < img.getHeight(); y++)
				for (int x = 0; x < img.getWidth(); x++) {
					int c = img.getRGB(x, y);
					if ((c >>> 24) >= 128) all.add(c | 0xFF000000);
				}
		}
		return all.stream().mapToInt(Integer::intValue).toArray();
	}

	private static String path_of(ItemModelDispatcher disp, Item item) {
		try {
			ItemModel model = disp.getDispatch(new ItemStack(item, 1));
			if (model == null) return null;
			IconCoordinate icon = model.getIcon(null, new ItemStack(item, 1));
			if (icon == null || icon.namespaceId == null) return null;
			return "/assets/" + icon.namespaceId.namespace() + "/textures/" + icon.namespaceId.value() + ".png";
		} catch (Throwable t) {
			return null;
		}
	}

	private static int[] stick_tones(TexturePackList list) {
		BufferedImage s = read(list, "/assets/minecraft/textures/item/stick.png");
		if (s == null) return STICK_FALLBACK;
		java.util.TreeMap<Integer, Integer> by_lum = new java.util.TreeMap<>();
		for (int y = 0; y < s.getHeight(); y++)
			for (int x = 0; x < s.getWidth(); x++) {
				int c = s.getRGB(x, y);
				if ((c >>> 24) < 128) continue;
				by_lum.put(lum(c), c | 0xFF000000);
			}
		if (by_lum.size() < 2) return STICK_FALLBACK;
		return by_lum.values().stream().mapToInt(Integer::intValue).toArray();
	}

	static BufferedImage paint(BufferedImage src, int[] stick, BufferedImage bone, boolean[][] mask_out) {
		int w = src.getWidth(), h = Math.min(src.getHeight(), w);
		int[] px = new int[w * h];
		src.getRGB(0, 0, w, h, px, 0, w);
		boolean[] handle = new boolean[px.length];
		int cnt = 0;
		for (int i = 0; i < px.length; i++) {
			int c = px[i];
			if ((c >>> 24) < 128) continue;
			for (int k : stick)
				if (dist2(c, k) < 8 * 8 * 2) { handle[i] = true; cnt++; break; }
		}
		if (cnt < 2) return null;
		if (mask_out != null) mask_out[0] = handle;
		return draw(px, w, h, handle, bone);
	}

	static BufferedImage paint_pattern(BufferedImage src, BufferedImage stick, BufferedImage bone) {
		boolean[] m = pattern_mask(src, stick);
		if (m == null) return null;
		int w = src.getWidth(), h = Math.min(src.getHeight(), w);
		int[] px = new int[w * h];
		src.getRGB(0, 0, w, h, px, 0, w);
		return draw(px, w, h, m, bone);
	}

	static boolean[] pattern_mask(BufferedImage src, BufferedImage stick) {
		int w = src.getWidth(), h = Math.min(src.getHeight(), w);
		if (stick.getWidth() != w || stick.getHeight() < h) return null;
		int[] px = new int[w * h], sp = new int[w * h];
		src.getRGB(0, 0, w, h, px, 0, w);
		stick.getRGB(0, 0, w, h, sp, 0, w);
		int[] tk = new int[sp.length];
		for (int i = 0; i < sp.length; i++) tk[i] = (sp[i] >>> 24) >= 128 ? 0 : -1;
		Map<Integer, Integer> total = new HashMap<>();
		int grip = -1, grip_s = Integer.MIN_VALUE;
		for (int i = 0; i < px.length; i++) {
			if ((px[i] >>> 24) < 128) continue;
			total.merge(px[i] | 0xFF000000, 1, Integer::sum);

			int sc = (i / w - i % w) * 4 + i / w;
			if (sc > grip_s) { grip_s = sc; grip = i; }
		}
		if (grip < 0) return null;

		boolean[] best = null;
		int best_n = 0;
		for (int dy = -h / 2; dy <= h / 2; dy++)
			for (int dx = -w / 2; dx <= w / 2; dx++) {
				Map<Integer, Integer> under = new HashMap<>();
				for (int i = 0; i < sp.length; i++) {
					if (tk[i] < 0) continue;
					int x = i % w + dx, y = i / w + dy;
					if (x < 0 || y < 0 || x >= w || y >= h) continue;
					int c = px[y * w + x];
					if ((c >>> 24) >= 128) under.merge(c | 0xFF000000, 1, Integer::sum);
				}
				java.util.Set<Integer> pal = new java.util.HashSet<>();
				int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
				for (Map.Entry<Integer, Integer> e : under.entrySet()) {
					int c = e.getKey(), u = e.getValue();
					if (u * 4 < total.get(c) * 3) continue;
					pal.add(c);
					lo = Math.min(lo, lum(c)); hi = Math.max(hi, lum(c));
				}
				if (pal.size() < 2 || hi - lo < 15000) continue;
				boolean[] under_t = new boolean[px.length];
				for (int i = 0; i < sp.length; i++) {
					if (tk[i] < 0) continue;
					int x = i % w + dx, y = i / w + dy;
					if (x < 0 || y < 0 || x >= w || y >= h) continue;
					int j = y * w + x;
					if ((px[j] >>> 24) >= 128 && pal.contains(px[j] | 0xFF000000)) under_t[j] = true;
				}

				boolean[] run = grow(under_t, w, h, grip);
				if (run == null) continue;

				java.util.Set<Integer> near = new java.util.HashSet<>();
				int gx = grip % w, gy = grip / w;
				for (int j = 0; j < px.length; j++)
					if (run[j] && Math.max(Math.abs(j % w - gx), Math.abs(j / w - gy)) <= 5) near.add(px[j] | 0xFF000000);
				if (near.size() < 2) continue;
				boolean[] ok = new boolean[px.length];
				for (int j = 0; j < px.length; j++) ok[j] = (px[j] >>> 24) >= 128 && near.contains(px[j] | 0xFF000000);
				boolean[] hit = grow(ok, w, h, grip);
				if (hit == null) continue;

				for (int j = 0; j < px.length; j++) if (under_t[j] && ok[j]) hit[j] = true;
				int n = 0, edge = 0;
				for (int j = 0; j < px.length; j++) {
					if (!hit[j]) continue;
					n++;
					if (open_side(px, tk, w, h, j % w, j / w, j % w - dx, j / w - dy)) edge++;
				}
				if (n > best_n && n >= 6 && edge * 4 >= n) { best_n = n; best = hit; }
			}
		return best == null || !thin(best, w) ? null : best;
	}

	private static boolean thin(boolean[] m, int w) {
		List<Integer> d = new java.util.ArrayList<>();
		for (int i = 0; i < m.length; i++) if (m[i]) d.add(i % w + i / w);
		if (d.isEmpty()) return false;
		java.util.Collections.sort(d);
		int mid = d.get(d.size() / 2), in = 0, band = Math.max(2, 2 * w / 16);
		for (int v : d) if (Math.abs(v - mid) <= band) in++;
		return in * 5 >= d.size() * 4;
	}

	private static boolean[] grow(boolean[] in, int w, int h, int grip) {
		int gx = grip % w, gy = grip / w, seed = -1;
		for (int r = 0; r <= 2 && seed < 0; r++)
			for (int y = gy - r; y <= gy + r && seed < 0; y++)
				for (int x = gx - r; x <= gx + r && seed < 0; x++)
					if (x >= 0 && y >= 0 && x < w && y < h && in[y * w + x]) seed = y * w + x;
		if (seed < 0) return null;
		boolean[] out = new boolean[in.length];
		java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
		q.add(seed); out[seed] = true;
		while (!q.isEmpty()) {
			int i = q.poll();
			for (int k = 0; k < 9; k++) {
				int nx = i % w + k % 3 - 1, ny = i / w + k / 3 - 1;
				if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
				int j = ny * w + nx;
				if (in[j] && !out[j]) { out[j] = true; q.add(j); }
			}
		}
		return out;
	}

	private static boolean open_side(int[] px, int[] tk, int w, int h, int x, int y, int sx, int sy) {
		for (int ey = -1; ey <= 1; ey++)
			for (int ex = -1; ex <= 1; ex++) {
				int ax = x + ex, ay = y + ey, tx = sx + ex, ty = sy + ey;
				boolean in_t = tx >= 0 && ty >= 0 && tx < w && ty < h && tk[ty * w + tx] >= 0;
				boolean empty = ax < 0 || ay < 0 || ax >= w || ay >= h || (px[ay * w + ax] >>> 24) == 0;
				if (empty && !in_t) return true;
			}
		return false;
	}

	static BufferedImage paint_like(BufferedImage src, boolean[] mask, BufferedImage stick, BufferedImage bone) {
		int w = src.getWidth(), h = Math.min(src.getHeight(), w);
		boolean[] pm = pattern_mask(src, stick);
		if (pm == null) return null;
		int[] px = new int[w * h];
		src.getRGB(0, 0, w, h, px, 0, w);
		if (mask == null || mask.length != px.length) return draw(px, w, h, pm, bone);
		java.util.Set<Integer> shades = new java.util.HashSet<>();
		for (int i = 0; i < px.length; i++) if (pm[i]) shades.add(px[i] | 0xFF000000);
		boolean[] mine = new boolean[px.length];
		int only_pm = 0;
		boolean agree = true;
		for (int i = 0; i < px.length && agree; i++) {
			mine[i] = mask[i] && (px[i] >>> 24) >= 128;
			if (pm[i] && !mine[i]) only_pm++;
			if (mine[i] && !pm[i]) {

				boolean close = false;
				for (int c : shades) if (dist2(px[i], c) < 20 * 20 * 3) { close = true; break; }
				agree = close;
			}
		}
		return draw(px, w, h, agree && only_pm <= 3 ? mine : pm, bone);
	}

	private static BufferedImage draw(int[] px, int w, int h, boolean[] handle, BufferedImage bone) {
		px = px.clone();

		int bot = -1, bot_s = Integer.MIN_VALUE;
		for (int i = 0; i < px.length; i++)
			if (handle[i] && i / w - i % w > bot_s) { bot_s = i / w - i % w; bot = i; }
		if (bot < 0) return null;

		int[] pom = pommel(px, handle, w, h, bot);
		int ax, ay;
		if (pom != null) {
			long sx = 0, sy = 0;
			for (int j : pom) { px[j] = 0; sx += j % w; sy += j / w; }
			ax = Math.round((float) sx / pom.length); ay = Math.round((float) sy / pom.length);
		} else {

			ay = 0;
			for (int i = 0; i < px.length; i++) if (handle[i]) ay = Math.max(ay, i / w);
			ax = w;
			for (int i = 0; i < px.length; i++) if (handle[i] && i / w >= ay - 1) ax = Math.min(ax, i % w);
		}

		int[] bp = new int[w * h];
		BufferedImage b = bone;
		if (b.getWidth() != w || b.getHeight() < h) {
			b = new BufferedImage(w, w, BufferedImage.TYPE_INT_ARGB);
			b.getGraphics().drawImage(bone.getSubimage(0, 0, bone.getWidth(), Math.min(bone.getHeight(), bone.getWidth())), 0, 0, w, w, null);
		}
		b.getRGB(0, 0, w, h, bp, 0, w);
		int ox = ax - BONE_X * w / 16, oy = ay - BONE_Y * w / 16;
		int[] out = new int[px.length];
		for (int y = 0; y < h; y++)
			for (int x = 0; x < w; x++) {
				int bx = x - ox, by = y - oy;
				if (bx < 0 || by < 0 || bx >= w || by >= h) continue;
				int c = bp[by * w + bx];
				if ((c >>> 24) != 0) out[y * w + x] = c;
			}

		int miss = 0, hc = 0;
		for (int i = 0; i < px.length; i++) {
			if (!handle[i]) continue;
			hc++;
			if (out[i] == 0) miss++;
		}
		if (miss > Math.max(3, hc / 4)) return null;

		for (int i = 0; i < px.length; i++) if (!handle[i] && (px[i] >>> 24) != 0) out[i] = px[i];
		seal(out, px, handle, w, h, ax, ay);

		BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		img.setRGB(0, 0, w, h, out, 0, w);
		return img;
	}

	private static void seal(int[] out, int[] px, boolean[] handle, int w, int h, int ax, int ay) {
		int[] nu = out.clone();
		for (int i = 0; i < px.length; i++) {
			if (!handle[i]) continue;
			int x = i % w, y = i / w, heads = 0;
			if (Math.max(Math.abs(x - ax), Math.abs(y - ay)) <= 3 * w / 16) continue;
			for (int d = 0; d < 4; d++) {
				int nx = x + (d == 0 ? 1 : d == 1 ? -1 : 0), ny = y + (d == 2 ? 1 : d == 3 ? -1 : 0);
				if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
				int j = ny * w + nx;
				if (!handle[j] && (px[j] >>> 24) != 0) heads++;
			}
			if (heads < 2) continue;

			int dark = 0, dl = Integer.MAX_VALUE;
			for (int dy = -2; dy <= 2; dy++)
				for (int dx = -2; dx <= 2; dx++) {
					int nx = x + dx, ny = y + dy;
					if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
					int j = ny * w + nx;
					if (handle[j] || (px[j] >>> 24) == 0) continue;
					if (lum(px[j]) < dl) { dl = lum(px[j]); dark = px[j]; }
				}
			if (dark != 0) nu[i] = dark;
		}
		System.arraycopy(nu, 0, out, 0, out.length);
	}

	private static int[] pommel(int[] px, boolean[] handle, int w, int h, int end) {
		int ex = end % w, ey = end / w, lim = ey - ex;
		int sx = ex - 1, sy = ey + 1;
		if (sx < 0 || sy >= h) return null;
		int s = sy * w + sx;
		if ((px[s] >>> 24) == 0 || handle[s]) return null;
		boolean[] seen = new boolean[px.length];
		java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
		List<Integer> got = new java.util.ArrayList<>();
		q.add(s); seen[s] = true;
		while (!q.isEmpty()) {
			int i = q.poll(); got.add(i);
			if (got.size() > 16) return null;
			int x = i % w, y = i / w;
			for (int d = 0; d < 4; d++) {
				int nx = x + (d == 0 ? 1 : d == 1 ? -1 : 0), ny = y + (d == 2 ? 1 : d == 3 ? -1 : 0);
				if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
				int j = ny * w + nx;
				if (seen[j] || handle[j] || (px[j] >>> 24) == 0 || ny - nx < lim) continue;
				seen[j] = true; q.add(j);
			}
		}
		return got.stream().mapToInt(Integer::intValue).toArray();
	}

	private static int dist2(int a, int b) {
		int dr = ((a >> 16) & 0xFF) - ((b >> 16) & 0xFF);
		int dg = ((a >> 8) & 0xFF) - ((b >> 8) & 0xFF);
		int db = (a & 0xFF) - (b & 0xFF);
		return dr * dr + dg * dg + db * db;
	}

	private static int lum(int c) {
		return ((c >> 16) & 0xFF) * 299 + ((c >> 8) & 0xFF) * 587 + (c & 0xFF) * 114;
	}

	private static BufferedImage read(TexturePackList list, String path) {
		List<TexturePack> sel = list.selectedPacks;
		for (int i = sel.size() - 1; i >= 0; i--) {
			TexturePack p = sel.get(i);
			if (p == inst) continue;
			try {
				if (!p.hasFile(path)) continue;
				try (InputStream in = p.getResourceAsStream(path)) {
					if (in != null) {
						BufferedImage img = ImageIO.read(in);
						if (img != null) return img;
					}
				}
			} catch (Throwable ignored) {}
		}
		try (InputStream in = BoneArt.class.getResourceAsStream(path)) {
			return in == null ? null : ImageIO.read(in);
		} catch (Throwable t) {
			return null;
		}
	}

	@Override
	public boolean hasFile(String path) {
		return armed && path != null && files.containsKey(path);
	}

	@Override
	public InputStream getResourceAsStream(String path) {
		byte[] d = armed && path != null ? files.get(path) : null;
		return d != null ? new ByteArrayInputStream(d) : super.getResourceAsStream(path);
	}
}
