package com.meatparker.terrainnpcmarkers;

import java.awt.Color;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RingPreset
{
	private String id;
	private String name;
	private int defaultRadius;
	private int argb;

	public static RingPreset create(String name, int defaultRadius, Color color)
	{
		return new RingPreset(
			UUID.randomUUID().toString(),
			name,
			Math.max(1, Math.min(15, defaultRadius)),
			color.getRGB()
		);
	}

	public Color getColor()
	{
		return new Color(argb, true);
	}

	public void setColor(Color color)
	{
		this.argb = color != null ? color.getRGB() : new Color(255, 80, 80, 200).getRGB();
	}

	@Override
	public String toString()
	{
		return name + " (" + defaultRadius + "t)";
	}
}
