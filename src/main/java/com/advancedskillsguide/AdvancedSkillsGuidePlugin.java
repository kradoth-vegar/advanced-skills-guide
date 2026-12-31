package com.advancedskillsguide;

import com.google.inject.Provides;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.ScriptEvent;
import net.runelite.api.ScriptID;
import net.runelite.api.SoundEffectID;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.input.KeyManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDependency;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.banktags.BankTagsPlugin;
import net.runelite.client.util.HotkeyListener;

@Slf4j
@PluginDescriptor(
	name = "Advanced Skills Guide",
	internalName = "advanced-skills-guide",
	description = "All skill guides in one window with materials and search, and a skill menu in your bank with everything you can make, to withdraw the materials",
	tags = {"skill", "skills", "skilling", "guide", "bank", "banking", "withdraw", "materials", "ingredients", "recipe", "recipes", "craft", "crafting", "smithing", "cooking", "herblore", "potion", "potions", "fletching", "construction", "runecraft", "runecrafting", "magic", "spells", "runes", "farming", "firemaking", "prayer", "sailing", "level", "unlocks", "search"}
)
@PluginDependency(BankTagsPlugin.class)
public class AdvancedSkillsGuidePlugin extends Plugin
{
	/** [clientscript,skill_guide_v2_init](skill, tab, first level, last level) */
	private static final int SCRIPT_INIT = 1902;
	/** [clientscript,skill_guide_v2_rebuild](first level, last level) */
	private static final int SCRIPT_REBUILD = 1903;
	/** [proc,skill_guide_v2_rebuild], which both of the above use to fill the window. */
	private static final int SCRIPT_BUILD = 1904;

	/** [clientscript,skill_guide_v2_tab_select](tab) */
	private static final int SCRIPT_SELECT_TAB = 1906;

	/** [clientscript,skill_guide_content_init](skill, tab, first level, last level), which fills the old guide. */
	private static final int SCRIPT_OLD_INIT = 9340;

	/** [clientscript,skill_guide_rebuild], which places the old guide after the screen has been resized. */
	private static final int SCRIPT_OLD_PLACE = 1898;

	private static final int TAB_OVERVIEW = 0;
	/** The levels that were just gained, instead of a section. */
	private static final int TAB_LEVEL_UP = 31;
	private static final int MAX_RESULTS = 100;
	private static final int MAX_AMOUNT_DIGITS = 7;
	private static final int SEARCH_BAR_OPACITY = 160;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ItemManager itemManager;

	@Inject
	private KeyManager keyManager;

	@Inject
	private ChatboxPanelManager chatboxPanelManager;

	@Inject
	private ChatMessageManager chatMessageManager;

	@Inject
	private AdvancedSkillsGuideConfig config;

	@Inject
	private BankSkills bankSkills;

	private IntFunction<String> itemName;
	private SkillPicker skillPicker;
	private MaterialRows materialRows;
	private GuideIndex index;
	private SearchResults searchResults;
	/** What the list shows while there is a search. */
	private List<GuideEntry> results = List.of();
	private GuideReplacement replacement;
	private boolean active;
	/** Whether the player has been told that this does not work with the old skill guide. */
	private boolean toldAboutOldGuide;

	private OwnedItems ownedItems;
	private BankRecipes bankRecipes;
	/** Whether the player has got or lost items that the list shows. */
	private boolean ownedChanged;

	/** The section of each skill that the player looked at last. */
	private final Map<Integer, Integer> lastTabs = new HashMap<>();
	/** Where the player came from, by clicking on search results and materials. */
	private final Deque<Place> history = new ArrayDeque<>();
	/** The entry to scroll to when the list has been built, or null. */
	private String scrollTarget;
	/** Where to scroll to when the list has been built, or -1. */
	private int scrollPosition = -1;

	private BackButton backButton;
	private SearchBar searchBar;
	/** The input of the search bar while the player is typing in it, or null. */
	private SearchInput searchInput;
	private String query = "";
	/** Whether the search hotkey does anything. */
	private volatile boolean searchable;

	/** The levels of the level-up section, which the game does not keep anywhere else. */
	private int firstLevel;
	private int lastLevel;

	private final HotkeyListener searchHotkey = new HotkeyListener(() -> config.searchHotkey())
	{
		@Override
		public void keyPressed(KeyEvent e)
		{
			if (searchable)
			{
				super.keyPressed(e);
			}
		}

		@Override
		public void hotkeyPressed()
		{
			clientThread.invokeLater(AdvancedSkillsGuidePlugin.this::toggleSearch);
		}
	};

	@Provides
	AdvancedSkillsGuideConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(AdvancedSkillsGuideConfig.class);
	}

	@Override
	protected void startUp() throws IOException
	{
		skillPicker = new SkillPicker(client, this::pick);
		final Recipes recipes = Recipes.load();
		bankRecipes = BankRecipes.load();
		itemName = id -> itemManager.getItemComposition(id).getMembersName();
		index = new GuideIndex(client, recipes, itemName);
		ownedItems = new OwnedItems(client, itemManager);
		materialRows = new MaterialRows(client, recipes, bankRecipes, itemName, index, ownedItems, new MaterialRows.Listener()
		{
			@Override
			public void onChange()
			{
				clientThread.invokeLater(AdvancedSkillsGuidePlugin.this::redraw);
			}

			@Override
			public void onSetAmount(String key, int amount)
			{
				clientThread.invokeLater(() -> openAmountInput(key, amount));
			}

			@Override
			public void onShowMaker(GuideEntry entry)
			{
				goTo(entry);
			}

			@Override
			public boolean canShowInBank(String key)
			{
				return bankSkills.canShow(key);
			}

			@Override
			public void onShowInBank(String key)
			{
				bankSkills.showNext(key);
			}
		});
		searchResults = new SearchResults(client, this::goTo);
		replacement = new GuideReplacement(client, this::pick);
		keyManager.registerKeyListener(searchHotkey);
		active = true;
		toldAboutOldGuide = false;
		updateBankSkills();
		clientThread.invokeLater(this::rebuild);
	}

	@Override
	protected void shutDown()
	{
		active = false;
		searchable = false;
		bankSkills.stop();
		keyManager.unregisterKeyListener(searchHotkey);
		final SkillPicker picker = skillPicker;
		clientThread.invokeLater(() ->
		{
			closeSearch();
			if (searchBar != null && searchBar.isCurrent())
			{
				searchBar.hide();
			}
			searchBar = null;
			if (backButton != null)
			{
				backButton.hide();
				backButton = null;
			}
			history.clear();
			if (replacement.isOpen())
			{
				replacement.restore();
				client.runScript(SCRIPT_OLD_INIT, client.getVarcIntValue(VarClientID.SKILL_GUIDE_V2_CURRENT_SKILL),
					client.getVarcIntValue(VarClientID.SKILL_GUIDE_V2_CURRENT_TAB), firstLevel, lastLevel);
				return;
			}
			picker.reserve(false, false);
			picker.draw(false, 0);
			rebuild();
		});
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		if (event.getGroupId() == InterfaceID.SKILL_GUIDE && !toldAboutOldGuide && !config.replaceOldGuide())
		{
			toldAboutOldGuide = true;
			chatMessageManager.queue(QueuedMessage.builder()
				.type(ChatMessageType.GAMEMESSAGE)
				.runeLiteFormattedMessage("Advanced Skills Guide needs the new skill guide. Turn on \"Always use the new"
					+ " skill guide\" in its settings, or the new-style skill guide in the settings of the game.")
				.build());
		}
	}

	@Subscribe
	public void onWidgetClosed(WidgetClosed event)
	{
		if (event.getGroupId() == InterfaceID.SKILL_GUIDE)
		{
			// Later, as the game is still closing it. It may also be opening it again.
			clientThread.invokeLater(replacement::closeWithOldGuide);
		}
	}

	@Subscribe
	public void onScriptPreFired(ScriptPreFired event)
	{
		switch (event.getScriptId())
		{
			case SCRIPT_INIT:
				keepLevels(event.getScriptEvent(), 3);
				break;
			case SCRIPT_OLD_INIT:
				keepLevels(event.getScriptEvent(), 3);
				break;
			case SCRIPT_REBUILD:
				keepLevels(event.getScriptEvent(), 1);
				break;
			case SCRIPT_SELECT_TAB:
				history.clear();
				// Leave the results. The game does nothing if it is the section that was open before.
				if (!query.isEmpty())
				{
					closeSearch();
					clientThread.invokeLater(this::rebuild);
				}
				break;
			case SCRIPT_BUILD:
				skillPicker.reserve(config.showSkills(), config.showSearch());
				break;
		}
	}

	@Subscribe
	public void onScriptPostFired(ScriptPostFired event)
	{
		if (event.getScriptId() == SCRIPT_OLD_INIT && config.replaceOldGuide())
		{
			clientThread.invokeLater(this::replaceOldGuide);
		}
		if (event.getScriptId() == SCRIPT_OLD_PLACE && replacement.isOpen())
		{
			replacement.layout();
		}
		if (event.getScriptId() != SCRIPT_BUILD)
		{
			return;
		}
		materialRows.clearLinks();
		final int skill = client.getVarcIntValue(VarClientID.SKILL_GUIDE_V2_CURRENT_SKILL);
		skillPicker.draw(config.showSkills(), skill);
		replacement.adapt();
		final int tab = client.getVarcIntValue(VarClientID.SKILL_GUIDE_V2_CURRENT_TAB);
		if (tab != TAB_LEVEL_UP)
		{
			lastTabs.put(skill, tab);
		}
		placeSearchBar();
		if (query.isEmpty())
		{
			if (config.showMaterials() && materialRows.add(entry -> skill, entry -> config.openMaterials(), config.showTools(), config.showOwned()))
			{
				// Later, as the game is running a script now
				clientThread.invokeLater(this::updateScrollbar);
			}
		}
		else
		{
			showResults();
		}
		scroll();
	}

	@Subscribe
	public void onMenuOpened(MenuOpened event)
	{
		if (!isOpen())
		{
			return;
		}
		final int skill = client.getVarcIntValue(VarClientID.SKILL_GUIDE_V2_CURRENT_SKILL);
		final WikiLinks.Page page = materialRows.findPage(client.getMouseCanvasPosition(), entry -> query.isEmpty() ? skill
			: entry < results.size() ? results.get(entry).getSkill().getId() : -1);
		if (page != null)
		{
			// Above Cancel
			WikiLinks.addToMenu(client, 1, page);
		}
	}

	/** Goes to the place that was asked for, now that the list is long enough. */
	private void scroll()
	{
		final Widget list = client.getWidget(InterfaceID.SkillGuideV2.LIST);
		int position = scrollPosition;
		if (scrollTarget != null)
		{
			position = materialRows.getPosition(scrollTarget);
		}
		scrollTarget = null;
		scrollPosition = -1;
		if (list != null && position >= 0)
		{
			list.setScrollY(Math.max(0, Math.min(position, list.getScrollHeight() - list.getHeight())));
			clientThread.invokeLater(this::updateScrollbar);
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			// It may be another account next time
			ownedItems.clear();
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		if (event.getContainerId() == InventoryID.INV || event.getContainerId() == InventoryID.BANK)
		{
			ownedItems.update(event.getContainerId(), event.getItemContainer());
			ownedChanged = true;
		}
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		ownedItems.onVarpChanged(event.getVarpId());
	}

	@Subscribe
	public void onClientTick(ClientTick event)
	{
		if (ownedItems.updatePotions())
		{
			ownedChanged = true;
			bankSkills.redraw();
		}
		final boolean open = isOpen();
		searchable = open && config.showSearch();
		if (!open)
		{
			if (searchBar != null)
			{
				closeSearch();
				searchBar = null;
				backButton = null;
				history.clear();
			}
			ownedChanged = false;
			return;
		}
		if (ownedChanged)
		{
			ownedChanged = false;
			if (config.showMaterials() && config.showOwned() && materialRows.isShowingOwned())
			{
				redraw();
			}
		}
		if (searchBar != null && searchBar.isCurrent())
		{
			if (searchable)
			{
				searchBar.draw(query, searchInput, "Search all skills (" + config.searchHotkey() + ")");
			}
			else
			{
				searchBar.hide();
			}
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (AdvancedSkillsGuideConfig.GROUP.equals(event.getGroup()) && !BankSkills.isOwnSetting(event.getKey()))
		{
			updateBankSkills();
			clientThread.invokeLater(() ->
			{
				if (!config.showSearch())
				{
					closeSearch();
				}
				rebuild();
			});
		}
	}

	private void updateBankSkills()
	{
		if (!config.showInBank())
		{
			bankSkills.stop();
			return;
		}
		bankSkills.start(index, bankRecipes, ownedItems, itemName);
	}

	private void placeSearchBar()
	{
		final Widget content = client.getWidget(InterfaceID.SkillGuideV2.CONTENT);
		final Widget page = client.getWidget(InterfaceID.SkillGuideV2.GUIDE_DATA);
		if (!config.showSearch() || content == null || page == null)
		{
			return;
		}
		if (searchBar == null || !searchBar.isCurrent())
		{
			searchBar = new SearchBar(content, SEARCH_BAR_OPACITY, () -> clientThread.invokeLater(this::openSearch),
				() -> clientThread.invokeLater(this::clearSearch));
		}
		if (backButton == null || !backButton.isCurrent())
		{
			backButton = new BackButton(content, () -> clientThread.invokeLater(this::goBack));
		}
		final int x = page.getRelativeX();
		final int y = page.getRelativeY() - SearchBar.HEIGHT - 4;
		final int backWidth = history.isEmpty() ? 0 : BackButton.WIDTH + 4;
		backButton.place(x, y, !history.isEmpty());
		searchBar.place(x + backWidth, y, page.getWidth() - backWidth);
	}

	private void toggleSearch()
	{
		if (searchInput != null)
		{
			clearSearch();
		}
		else
		{
			openSearch();
		}
	}

	private void openSearch()
	{
		if (!active || !searchable || !isOpen() || searchInput != null)
		{
			return;
		}
		final SearchInput input = new SearchInput(chatboxPanelManager, clientThread, true,
			() -> clientThread.invokeLater(this::clearSearch));
		input.prompt("Type to search all skill guides")
			.value(query)
			// Select the previous search, so that typing replaces it
			.cursorAt(0, query.length())
			.onChanged((String value) -> clientThread.invokeLater(() ->
			{
				// It may have been closed since, such as when a result was clicked
				if (searchInput == input)
				{
					search(value);
				}
			}))
			.onClose(() ->
			{
				if (searchInput == input)
				{
					searchInput = null;
				}
			});
		searchInput = input;
		chatboxPanelManager.openInput(input);
	}

	private void clearSearch()
	{
		closeSearch();
		rebuild();
	}

	/** Forgets the search, without showing the section that was open before. */
	private void closeSearch()
	{
		query = "";
		final SearchInput input = searchInput;
		searchInput = null;
		if (input != null && chatboxPanelManager.getCurrentInput() == input)
		{
			chatboxPanelManager.close();
		}
	}

	private void search(String value)
	{
		final String newQuery = value.trim().isEmpty() ? "" : value;
		if (!active || !isOpen() || newQuery.equals(query))
		{
			return;
		}
		history.clear();
		query = newQuery;
		if (query.isEmpty())
		{
			rebuild();
			return;
		}
		final Widget list = client.getWidget(InterfaceID.SkillGuideV2.LIST);
		if (list != null)
		{
			list.setScrollY(0);
		}
		showResults();
	}

	private void showResults()
	{
		final List<GuideEntry> found = index.search(query, MAX_RESULTS);
		results = found;
		materialRows.clearLinks();
		if (searchResults.show(found))
		{
			if (config.showMaterials())
			{
				materialRows.add(entry -> found.get(entry).getSkill().getId(),
					entry -> config.openMaterials() || GuideIndex.isFoundByMaterial(found.get(entry), query), config.showTools(), config.showOwned());
			}
			clientThread.invokeLater(this::updateScrollbar);
		}
	}

	/** Goes to an entry and opens its materials. The player can go back from there. */
	private void goTo(GuideEntry entry)
	{
		clientThread.invokeLater(() ->
		{
			final Widget list = client.getWidget(InterfaceID.SkillGuideV2.LIST);
			if (!active || list == null)
			{
				return;
			}
			history.push(new Place(client.getVarcIntValue(VarClientID.SKILL_GUIDE_V2_CURRENT_SKILL),
				client.getVarcIntValue(VarClientID.SKILL_GUIDE_V2_CURRENT_TAB), firstLevel, lastLevel, query, list.getScrollY()));
			materialRows.open(entry.getKey(), config.openMaterials());
			scrollTarget = entry.getKey();
			open(entry.getSkill().getId(), entry.getTab(), 0, 0, "");
		});
	}

	private void goBack()
	{
		if (active && isOpen() && !history.isEmpty())
		{
			final Place place = history.pop();
			scrollPosition = place.getScroll();
			open(place.getSkill(), place.getTab(), place.getFirstLevel(), place.getLastLevel(), place.getQuery());
		}
	}

	private void openAmountInput(String key, int amount)
	{
		if (!active || !isOpen())
		{
			return;
		}
		chatboxPanelManager.openTextInput("How many do you want to make? (leave empty to make it once)")
			.addCharValidator(c -> c >= '0' && c <= '9')
			.value(amount == 0 ? "" : Integer.toString(amount))
			.onDone((String value) -> clientThread.invokeLater(() ->
			{
				final String digits = value.length() > MAX_AMOUNT_DIGITS ? value.substring(0, MAX_AMOUNT_DIGITS) : value;
				materialRows.setAmount(key, digits.isEmpty() ? 0 : Integer.parseInt(digits));
				redraw();
			}))
			.build();
	}

	/** The game has filled the old guide now, so it is known which skill it is for. */
	private void replaceOldGuide()
	{
		if (active && replacement.open())
		{
			closeSearch();
			client.runScript(SCRIPT_INIT, client.getVarcIntValue(VarClientID.SKILL_GUIDE_V2_CURRENT_SKILL),
				client.getVarcIntValue(VarClientID.SKILL_GUIDE_V2_CURRENT_TAB), firstLevel, lastLevel);
		}
	}

	private void keepLevels(ScriptEvent event, int index)
	{
		final Object[] arguments = event == null ? null : event.getArguments();
		if (arguments != null && arguments.length > index + 1
			&& arguments[index] instanceof Integer && arguments[index + 1] instanceof Integer)
		{
			firstLevel = (Integer) arguments[index];
			lastLevel = (Integer) arguments[index + 1];
		}
	}

	/** Shows another skill, at the section that the player looked at last. */
	private void pick(int skill)
	{
		clientThread.invokeLater(() ->
		{
			if (active && isOpen())
			{
				history.clear();
				open(skill, lastTabs.getOrDefault(skill, TAB_OVERVIEW), 0, 0, "");
			}
		});
	}

	/** Shows another section, the way the game itself does it. It has the whole guide on the client. */
	private void open(int skill, int tab, int first, int last, String newQuery)
	{
		closeSearch();
		query = newQuery;
		client.playSoundEffect(SoundEffectID.UI_BOOP);
		client.runScript(SCRIPT_INIT, skill, tab, first, last);
	}

	private void rebuild()
	{
		if (isOpen())
		{
			client.runScript(SCRIPT_REBUILD, firstLevel, lastLevel);
		}
	}

	/** After materials have been opened or closed. */
	private void redraw()
	{
		final Widget list = client.getWidget(InterfaceID.SkillGuideV2.LIST);
		if (!active || list == null)
		{
			return;
		}
		// The list is shorter until the materials are back in it, and the game scrolls up to fit that
		final int scroll = list.getScrollY();
		if (query.isEmpty())
		{
			rebuild();
		}
		else
		{
			showResults();
		}
		list.setScrollY(Math.max(0, Math.min(scroll, list.getScrollHeight() - list.getHeight())));
		clientThread.invokeLater(this::updateScrollbar);
	}

	private void updateScrollbar()
	{
		final Widget list = client.getWidget(InterfaceID.SkillGuideV2.LIST);
		if (active && list != null)
		{
			client.runScript(ScriptID.UPDATE_SCROLLBAR, InterfaceID.SkillGuideV2.LIST_SCROLLER, InterfaceID.SkillGuideV2.LIST, list.getScrollY());
		}
	}

	private boolean isOpen()
	{
		return client.getWidget(InterfaceID.SkillGuideV2.UNIVERSE) != null;
	}
}
