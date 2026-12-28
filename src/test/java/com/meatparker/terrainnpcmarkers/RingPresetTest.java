package com.meatparker.terrainnpcmarkers;

import java.awt.Color;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class RingPresetTest
{
	@Test
	public void createClampsRadiusToSupportedRange()
	{
		Color color = new Color(20, 40, 60, 80);

		assertEquals(1, RingPreset.create("Too small", 0, color).getDefaultRadius());
		assertEquals(15, RingPreset.create("Too large", 16, color).getDefaultRadius());
	}

	@Test
	public void preservesPresetColorIncludingAlpha()
	{
		Color color = new Color(20, 40, 60, 80);

		assertEquals(color, RingPreset.create("Test", 4, color).getColor());
	}
}
