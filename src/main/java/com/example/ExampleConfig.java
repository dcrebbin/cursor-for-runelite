package com.example;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;

@ConfigGroup("example")
public interface ExampleConfig extends Config
{
	@ConfigSection(
		name = "General",
		description = "General plugin settings",
		position = 0
	)
	String generalSection = "general";

	@ConfigSection(
		name = "Cursor Agent",
		description = "Settings for cursor-agent integration",
		position = 1
	)
	String cursorAgentSection = "cursorAgent";

	@ConfigItem(
		keyName = "cursorAgentEnabled",
		name = "Enable Cursor Agent",
		description = "Enable or disable cursor-agent integration",
		section = cursorAgentSection,
		position = 0
	)
	default boolean cursorAgentEnabled()
	{
		return true;
	}

	@ConfigItem(
		keyName = "cursorAgentTimeout",
		name = "Response Timeout (seconds)",
		description = "Maximum time to wait for cursor-agent response",
		section = cursorAgentSection,
		position = 1
	)
	@Range(min = 10, max = 300)
	default int cursorAgentTimeout()
	{
		return 60;
	}

	@ConfigItem(
		keyName = "showNotifications",
		name = "Show Notifications",
		description = "Show notifications when cursor-agent responds",
		section = cursorAgentSection,
		position = 2
	)
	default boolean showNotifications()
	{
		return true;
	}

	@ConfigItem(
		keyName = "logResponses",
		name = "Log Responses",
		description = "Log cursor-agent responses to the RuneLite log",
		section = cursorAgentSection,
		position = 3
	)
	default boolean logResponses()
	{
		return false;
	}
}
