package com.example;

import com.google.inject.Provides;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.events.GameStateChanged;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;

import java.awt.image.BufferedImage;

@Slf4j
@PluginDescriptor(
	name = "Cursor Agent",
	description = "Send commands to cursor-agent and receive responses",
	tags = {"cursor", "agent", "ai", "chat"}
)
public class ExamplePlugin extends Plugin
{

	@Inject
	private Client client;

	@Inject
	private ExampleConfig config;

	@Inject
	private ClientToolbar clientToolbar;

	private CursorAgentClient cursorAgent;
	private CursorAgentPanel panel;
	private NavigationButton navButton;

	@Override
	protected void startUp() throws Exception
	{
		log.debug("Cursor Agent plugin started!");
		
		cursorAgent = new CursorAgentClient();
		
		if (cursorAgent.isAvailable())
		{
			log.info("cursor-agent is available");
		}
		else
		{
			log.warn("cursor-agent is not available - install with: curl https://cursor.com/install -fsS | bash");
		}

		// Create the panel
		panel = new CursorAgentPanel(cursorAgent, config);

		// Create navigation button for the sidebar
		navButton = NavigationButton.builder()
			.tooltip("Cursor Agent")
			.icon(createDefaultIcon())
			.priority(5)
			.panel(panel)
			.build();

		// Add to toolbar if enabled
		if (config.cursorAgentEnabled())
		{
			clientToolbar.addNavigation(navButton);
		}
	}

	@Override
	protected void shutDown() throws Exception
	{
		log.debug("Cursor Agent plugin stopped!");
		
		if (navButton != null)
		{
			clientToolbar.removeNavigation(navButton);
		}
		
		cursorAgent = null;
		panel = null;
		navButton = null;
	}

	/**
	 * Creates a simple default icon if the resource isn't found
	 */
	private BufferedImage createDefaultIcon()
	{
		BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		java.awt.Graphics2D g = image.createGraphics();
		g.setColor(new java.awt.Color(70, 130, 180));
		g.fillRoundRect(0, 0, 16, 16, 4, 4);
		g.setColor(java.awt.Color.WHITE);
		g.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 10));
		g.drawString("C", 4, 12);
		g.dispose();
		return image;
	}

	/**
	 * Sends a command to cursor-agent and returns the response.
	 * @param command The command/prompt to send
	 * @return The response from cursor-agent, or null if an error occurred
	 */
	public String askCursorAgent(String command)
	{
		if (cursorAgent == null || !config.cursorAgentEnabled())
		{
			log.error("CursorAgentClient not initialized or disabled");
			return null;
		}

		try
		{
			String response = cursorAgent.sendCommand(command, config.cursorAgentTimeout());
			
			if (config.logResponses())
			{
				log.info("cursor-agent response: {}", response);
			}
			else
			{
				log.debug("cursor-agent response: {}", response);
			}
			
			return response;
		}
		catch (Exception e)
		{
			log.error("Error communicating with cursor-agent", e);
			return null;
		}
	}

	/**
	 * Sends a command to cursor-agent asynchronously (non-blocking).
	 * Use this for commands that might take a while.
	 * @param command The command/prompt to send
	 * @param callback Called when the response is received
	 */
	public void askCursorAgentAsync(String command, java.util.function.Consumer<String> callback)
	{
		if (cursorAgent == null || !config.cursorAgentEnabled())
		{
			log.error("CursorAgentClient not initialized or disabled");
			callback.accept(null);
			return;
		}

		cursorAgent.sendCommandAsync(command)
			.thenAccept(response -> {
				if (config.logResponses())
				{
					log.info("cursor-agent response: {}", response);
				}
				callback.accept(response);
			})
			.exceptionally(e -> {
				log.error("Error communicating with cursor-agent", e);
				callback.accept(null);
				return null;
			});
	}

	/**
	 * Gets the CursorAgentClient instance for direct access
	 * @return The CursorAgentClient instance
	 */
	public CursorAgentClient getCursorAgentClient()
	{
		return cursorAgent;
	}

	/**
	 * Checks if cursor-agent is available
	 * @return true if cursor-agent is available and enabled
	 */
	public boolean isCursorAgentAvailable()
	{
		return cursorAgent != null && config.cursorAgentEnabled() && cursorAgent.isAvailable();
	}

	@Provides
	ExampleConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(ExampleConfig.class);
	}
}
