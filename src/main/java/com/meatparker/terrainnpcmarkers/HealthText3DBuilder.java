package com.meatparker.terrainnpcmarkers;

import java.awt.Color;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.Model;
import net.runelite.api.ModelData;

public class HealthText3DBuilder
{
	private static final Color OUTLINE_COLOR = new Color(18, 18, 18, 240);

	private static final int[] DIGIT_MASKS = {
		0b1110111, 0b0100100, 0b1011101, 0b1101101, 0b0101110,
		0b1101011, 0b1111011, 0b0100101, 0b1111111, 0b1101111
	};

	private final Map<String, Model> modelCache = new LinkedHashMap<String, Model>(256, 0.75f, true)
	{
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Model> eldest)
		{
			return size() > 400;
		}
	};

	public void clearCache()
	{
		modelCache.clear();
	}

	public Model getOrBuildModel(Client client, String text, int charWidth, Color textColor, boolean darkOutline, int cameraPitch)
	{
		if (text == null || text.isEmpty() || textColor.getAlpha() <= 0)
		{
			return null;
		}

		String key = text + "|" + charWidth + "|" + textColor.getRGB() + "|" + darkOutline + "|" + cameraPitch;
		Model cached = modelCache.get(key);
		if (cached != null)
		{
			return cached;
		}

		Model built = buildTextModel(client, text, charWidth, textColor, darkOutline, cameraPitch);
		if (built != null)
		{
			modelCache.put(key, built);
		}
		return built;
	}

	private Model buildTextModel(Client client, String text, int w, Color fg, boolean outline, int cameraPitch)
	{
		int h = w * 2, thick = Math.max(2, w / 4), gap = Math.max(3, w / 3);
		int step = w + gap, x = -((text.length() * step - gap) / 2);
		List<ModelData> parts = new ArrayList<>();
		for (char c : text.toCharArray())
		{
			if (c >= '0' && c <= '9')
			{
				addGlyph(client, parts, DIGIT_MASKS[c - '0'], x, w, h, thick, fg, outline, cameraPitch);
			}
			else if (c == '%')
			{
				addPct(client, parts, x, w, h, thick, fg, outline, cameraPitch);
			}

			x += step;
		}
		ModelData merged = parts.isEmpty() ? null : client.mergeModels(parts.toArray(new ModelData[0]));
		return merged == null ? null : merged.light(127, 768, -50, -10, -50);
	}

	private void addGlyph(Client c, List<ModelData> p, int m, int x, int w, int h, int t, Color fg, boolean out, int cameraPitch)
	{
		int hh = h / 2, top = -hh, mid = -(t / 2), bot = hh - t;
		if ((m & 1) != 0)
		{
			rect(c, p, x, top, w, t, fg, out, cameraPitch);
		}
		if ((m & 2) != 0)
		{
			rect(c, p, x, top, t, hh, fg, out, cameraPitch);
		}
		if ((m & 4) != 0)
		{
			rect(c, p, x + w - t, top, t, hh, fg, out, cameraPitch);
		}
		if ((m & 8) != 0)
		{
			rect(c, p, x, mid, w, t, fg, out, cameraPitch);
		}
		if ((m & 16) != 0)
		{
			rect(c, p, x, 0, t, hh, fg, out, cameraPitch);
		}
		if ((m & 32) != 0)
		{
			rect(c, p, x + w - t, 0, t, hh, fg, out, cameraPitch);
		}
		if ((m & 64) != 0)
		{
			rect(c, p, x, bot, w, t, fg, out, cameraPitch);
		}
	}

	private void addPct(Client c, List<ModelData> p, int x, int w, int h, int t, Color fg, boolean out, int cameraPitch)
	{
		int hh = h / 2, dot = Math.max(3, w / 3);
		rect(c, p, x, -hh, dot, dot, fg, out, cameraPitch);
		rect(c, p, x + w - dot, hh - dot, dot, dot, fg, out, cameraPitch);
		rect(c, p, x + (w / 2) - (t / 2), -hh, t, h, fg, out, cameraPitch);
	}

	private void rect(Client c, List<ModelData> p, int x, int y, int w, int h, Color fg, boolean out, int cameraPitch)
	{
		if (out)
		{
			ModelData bg = quad(c, x - 2, y - 2, w + 4, h + 4, 2, OUTLINE_COLOR, cameraPitch);
			if (bg != null)
			{
				p.add(bg);
			}
		}
		ModelData front = quad(c, x, y, w, h, 0, fg, cameraPitch);
		if (front != null)
		{
			p.add(front);
		}
	}

	private ModelData quad(Client c, int x, int y, int w, int h, int z, Color col, int cameraPitch)
	{
		ModelData base = c.loadModelData(3167);
		if (base == null)
		{
			return null;
		}

		ModelData md = base.cloneVertices().cloneColors().cloneTransparencies(true);
		float[] vx = md.getVerticesX(), vy = md.getVerticesY(), vz = md.getVerticesZ();

		double pitchRad = cameraPitch * (Math.PI / 1024.0);
		double cosP = Math.cos(pitchRad);
		double sinP = Math.sin(pitchRad);

		for (int i = 0; i < md.getVerticesCount(); i++)
		{
			boolean r = vx[i] >= 0, b = vz[i] >= 0;
			float px = r ? x + w : x;
			float py = b ? y + h : y;
			float pz = z;

			vx[i] = px;
			vy[i] = (float) (py * cosP - pz * sinP);
			vz[i] = (float) (py * sinP + pz * cosP);
		}

		float[] hsb = Color.RGBtoHSB(col.getRed(), col.getGreen(), col.getBlue(), null);
		short hsl = (short) ((((int) (hsb[0] * 63f) & 0x3F) << 10) | (((int) (hsb[1] * 7f) & 0x07) << 7) | ((int) (hsb[2] * 127f) & 0x7F));
		short[] cols = md.getFaceColors();
		for (int i = 0; i < cols.length; i++)
		{
			cols[i] = hsl;
		}

		byte alpha = (byte) Math.min(254, Math.max(0, 255 - col.getAlpha()));
		byte[] tr = md.getFaceTransparencies();
		if (tr != null)
		{
			for (int i = 0; i < tr.length; i++)
			{
				tr[i] = alpha;
			}
		}

		return md;
	}
}
