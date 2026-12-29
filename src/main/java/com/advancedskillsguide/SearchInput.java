package com.advancedskillsguide;

import java.awt.event.KeyEvent;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.game.chatbox.ChatboxTextInput;

/**
 * Handles the typing for the search bar. It takes over the chatbox like any other input, so that nothing is typed in
 * the chat meanwhile, but only shows a hint there: the text itself is drawn in the search bar.
 */
class SearchInput extends ChatboxTextInput
{
	private final ChatboxPanelManager chatboxPanelManager;
	private final Runnable onEscape;

	SearchInput(ChatboxPanelManager chatboxPanelManager, ClientThread clientThread, Runnable onEscape)
	{
		super(chatboxPanelManager, clientThread);
		this.chatboxPanelManager = chatboxPanelManager;
		this.onEscape = onEscape;
	}

	@Override
	protected void update()
	{
		ChatboxHint.draw(chatboxPanelManager.getContainerWidget(), getPrompt(),
			"Enter: keep the results - Esc: clear the search");
	}

	@Override
	public void keyPressed(KeyEvent e)
	{
		switch (e.getKeyCode())
		{
			case KeyEvent.VK_ESCAPE:
				e.consume();
				onEscape.run();
				return;
			case KeyEvent.VK_UP:
			case KeyEvent.VK_DOWN:
				// There is only one line
				e.consume();
				return;
			default:
				super.keyPressed(e);
		}
	}
}
