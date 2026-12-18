package com.meatparker.terrainnpcmarkers;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class RunPlugin
{
	public static void main(String[] args) throws Exception
	{
		List<String> argList = new ArrayList<>(Arrays.asList(args));
		if (!argList.contains("--developer-mode"))
		{
			argList.add("--developer-mode");
		}
		if (!argList.contains("--debug"))
		{
			argList.add("--debug");
		}

		ExternalPluginManager.loadBuiltin(
			GroundNpcHighlightPlugin.class
		);
		RuneLite.main(argList.toArray(new String[0]));
	}
}
