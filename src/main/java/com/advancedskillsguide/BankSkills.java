package com.advancedskillsguide;

import java.awt.event.KeyEvent;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.stream.Stream;
import javax.inject.Inject;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.MenuAction;
import net.runelite.api.Point;
import net.runelite.api.ScriptID;
import net.runelite.api.SoundEffectID;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.ScriptCallbackEvent;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetDrag;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.input.KeyManager;
import net.runelite.client.plugins.bank.BankSearch;
import net.runelite.client.plugins.banktags.BankTagsService;
import net.runelite.client.util.HotkeyListener;

/**
 * The skills in the bank: everything that can be made with a skill, and the materials for it, to take out. This is not
 * registered for events while it is turned off.
 */
class BankSkills implements BankWindow.Listener
{
	/** After the other plugins that change the bank, so that theirs is not shown on top. */
	private static final int LAST = -100;
	/** The first parts of the bank are the items, then follow the lines between the tabs. */
	private static final int BANK_SLOTS = 1410;
	private static final int LAST_NORMAL_TAB = 9;
	private static final int TAB_POTION_STORAGE = 15;
	/** Where the height of the bank is on the stack of [proc,bankmain_finishbuilding], from the end. */
	private static final int HEIGHT_ARGUMENT = 9;
	private static final String SEPARATOR = "\t";

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ItemManager itemManager;

	@Inject
	private KeyManager keyManager;

	@Inject
	private ConfigManager configManager;

	@Inject
	private ChatboxPanelManager chatboxPanelManager;

	@Inject
	private ChatMessageManager chatMessageManager;

	@Inject
	private EventBus eventBus;

	@Inject
	private BankSearch bankSearch;

	@Inject
	private BankTagsService bankTags;

	@Inject
	private AdvancedSkillsGuideConfig config;

	private IntFunction<String> itemName;
	private BankIndex index;
	private OwnedItems ownedItems;
	private BankButton toggleButton;
	private BankWindow window;
	private final Set<String> closedSections = new HashSet<>();

	private boolean active;
	/** Whether the bank shows the skills instead of the items. */
	private boolean open;
	private BankPlace place = BankPlace.START;
	/** The things to make that the player came from, by asking how to make a material. */
	private final Deque<BankPlace> history = new ArrayDeque<>();
	/** Whether the bank was just opened with the skills. Other plugins open their tag then, which has to be closed first. */
	private boolean opening;
	/** Whether the place has been read from the settings of this account. */
	private boolean loaded;

	private BankArrangements arrangements;
	private BankFavourites favourites;
	private BankLayout layout;
	/** The items of the layout that are in the bank. */
	private final Set<Integer> placed = new HashSet<>();
	/** The items that were in the bank since the player opened the recipe. They keep their spot when the last is taken out. */
	private final Set<Integer> seen = new HashSet<>();

	/** The item the player is dragging, or -1. */
	private int draggedItem = -1;
	private int targetSlot = -1;

	/** Whether the window has to be drawn again. */
	private boolean dirty;
	/** What the window was drawn for, to notice when the bank has another size or was scrolled. */
	private int drawnFor;

	/** The input of the search bar while the player is typing in it, or null. */
	private SearchInput searchInput;
	/** Whether the hotkeys do anything. This is read from another thread. */
	private volatile boolean searchable;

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
			clientThread.invokeLater(BankSkills.this::openSearch);
		}
	};

	private final HotkeyListener closeHotkey = new HotkeyListener(() -> config.bankCloseHotkey())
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
			clientThread.invokeLater(() ->
			{
				if (isShown())
				{
					client.playSoundEffect(SoundEffectID.UI_BOOP);
					close();
				}
			});
		}
	};

	/** @param guide has everything in the skill guides */
	void start(GuideIndex guide, BankRecipes recipes, OwnedItems ownedItems, IntFunction<String> itemName)
	{
		if (active)
		{
			return;
		}
		this.ownedItems = ownedItems;
		this.itemName = itemName;
		index = new BankIndex(guide, recipes, itemName);
		arrangements = new BankArrangements(configManager);
		favourites = new BankFavourites(configManager);
		loaded = false;
		dirty = true;
		active = true;
		keyManager.registerKeyListener(searchHotkey);
		keyManager.registerKeyListener(closeHotkey);
		eventBus.register(this);
	}

	void stop()
	{
		if (!active)
		{
			return;
		}
		eventBus.unregister(this);
		keyManager.unregisterKeyListener(searchHotkey);
		keyManager.unregisterKeyListener(closeHotkey);
		searchable = false;
		active = false;
		clientThread.invokeLater(() ->
		{
			if (active)
			{
				// Turned on again already
				return;
			}
			closeSearchInput();
			final boolean wasOpen = open && !isPotionStorageOpen();
			open = false;
			resetPlace();
			if (toggleButton != null)
			{
				toggleButton.setHidden(true);
				toggleButton = null;
			}
			if (window != null && client.getWidget(InterfaceID.Bankmain.UNIVERSE) != null)
			{
				window.hide();
				if (wasOpen)
				{
					bankSearch.layoutBank();
				}
			}
			window = null;
		});
	}

	/** Whether a setting is where this remembers something, and not something the player has changed. */
	static boolean isOwnSetting(String key)
	{
		return AdvancedSkillsGuideConfig.BANK_PLACE_KEY.equals(key) || BankFavourites.KEY.equals(key) || key.startsWith(BankArrangements.KEY_PREFIX);
	}

	/** @param key see {@link Recipes#key} */
	boolean canShow(String key)
	{
		return active && index.get(key) != null;
	}

	/** Opens the bank with the materials of an entry the next time. */
	void showNext(String key)
	{
		if (!canShow(key))
		{
			return;
		}
		load();
		final BankEntry entry = index.get(key);
		history.clear();
		place = BankPlace.START.withSkill(entry.getSkill()).withEntry(entry);
		open = true;
		save();
		chatMessageManager.queue(QueuedMessage.builder()
			.type(ChatMessageType.GAMEMESSAGE)
			.runeLiteFormattedMessage("Open your bank to take out the materials for " + entry.getName() + ".")
			.build());
	}

	// ---- The bank

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		if (event.getGroupId() == InterfaceID.BANKMAIN)
		{
			// Before the bank is filled, so that it opens with what was open last time
			load();
			seen.clear();
			opening = open;
			dirty = true;
		}
	}

	@Subscribe
	public void onWidgetClosed(WidgetClosed event)
	{
		if (event.getGroupId() == InterfaceID.BANKMAIN && event.isUnload())
		{
			searchable = false;
			window = null;
			if (toggleButton != null)
			{
				// It may be outside of the bank, so it does not close with it
				toggleButton.setHidden(true);
			}
			clientThread.invokeLater(this::closeSearchInput);
			if (!config.bankRemember())
			{
				open = false;
				resetPlace();
			}
		}
	}

	@Subscribe(priority = LAST)
	public void onScriptCallbackEvent(ScriptCallbackEvent event)
	{
		// Group storage asks the same questions
		if (!isShown() || client.getWidget(InterfaceID.Bankmain.ITEMS) == null)
		{
			return;
		}
		final int[] stack = client.getIntStack();
		final int size = client.getIntStackSize();
		switch (event.getEventName())
		{
			case "getSearchingTagTab":
			case "bankBuildTab":
				// All tabs together, without the lines between them
				stack[size - 1] = 1;
				break;
			case "bankSearchFilter":
				stack[size - 2] = isMaterial(stack[size - 1]) ? 1 : 0;
				break;
		}
	}

	private boolean isMaterial(int bankItem)
	{
		final BankRecipe recipe = place.getRecipe();
		if (recipe == null || bankItem <= 0)
		{
			return false;
		}
		final int item = itemManager.canonicalize(bankItem);
		return recipe.getMaterials().stream().anyMatch(material -> material.getItems().contains(item))
			|| recipe.getSteps().stream().flatMap(step -> step.getMaterials().stream()).anyMatch(material -> material.getItems().contains(item))
			|| config.bankShowTools() && Stream.concat(Stream.of(recipe.getTools(), recipe.getHelpers()),
			recipe.getSteps().stream().map(BankRecipe.Step::getTools)).flatMap(Collection::stream)
			.anyMatch(tool -> tool.getItems().contains(item));
	}

	@Subscribe(priority = LAST)
	public void onScriptPreFired(ScriptPreFired event)
	{
		switch (event.getScriptId())
		{
			case ScriptID.BANKMAIN_INIT:
				if (isShown())
				{
					// The game goes back to the tab that was open last
					client.setVarbit(VarbitID.BANK_CURRENTTAB, 0);
				}
				break;
			case ScriptID.BANKMAIN_BUILD:
				final int tab = client.getVarbitValue(VarbitID.BANK_CURRENTTAB);
				if (isShown() && tab > 0 && tab <= LAST_NORMAL_TAB)
				{
					client.setVarbit(VarbitID.BANK_CURRENTTAB, 0);
				}
				break;
			case ScriptID.BANKMAIN_SEARCH_TOGGLE:
				if (isShown())
				{
					// By the hotkey of the bank. Clicking on the button has closed the skills already.
					clientThread.invokeLater(this::openSearch);
				}
				break;
			case ScriptID.BANKMAIN_FINISHBUILDING:
				if (isShown())
				{
					client.getIntStack()[client.getIntStackSize() - HEIGHT_ARGUMENT] = layOut();
					setTitle();
					dirty = true;
				}
				break;
		}
	}

	/**
	 * Moves the items of the bank to their place.
	 *
	 * @return the height of it all
	 */
	private int layOut()
	{
		layout = null;
		placed.clear();
		final Widget items = client.getWidget(InterfaceID.Bankmain.ITEMS);
		final BankRecipe recipe = place.getRecipe();
		final Widget[] slots = items == null ? null : items.getDynamicChildren();
		if (slots == null)
		{
			return 0;
		}

		final int count = Math.min(slots.length, BANK_SLOTS);
		final Widget[] shown = new Widget[count];
		for (int i = 0; i < count; i++)
		{
			final Widget slot = slots[i];
			if (slot != null && !slot.isSelfHidden())
			{
				if (slot.getItemId() != ItemID.BLANKOBJECT && isMaterial(slot.getItemId()))
				{
					shown[i] = slot;
					seen.add(itemManager.canonicalize(slot.getItemId()));
				}
				slot.setHidden(true);
			}
		}
		if (recipe == null)
		{
			return 0;
		}

		layout = BankLayout.of(recipe, config.bankShowTools(), BankWindow.headerHeight(place), seen::contains, itemName);
		final Map<Integer, Integer> arranged = arrangements.get(place);
		if (!arranged.isEmpty())
		{
			layout = layout.arrange(arranged, BankWindow.headerHeight(place));
		}
		for (BankLayout.Cell cell : layout.getCells())
		{
			final Widget slot = find(shown, cell.getItemId());
			// Instead of its placeholder, what is in the potion storage can be taken out
			if (slot != null && (slot.getItemQuantity() > 0 || ownedItems.getStoredPotion(cell.getItemId()) == null))
			{
				slot.setHidden(false);
				slot.setOriginalX(cell.getX());
				slot.setOriginalY(cell.getY());
				slot.revalidate();
				placed.add(cell.getItemId());
			}
		}
		return layout.getHeight();
	}

	/** The item in the bank, or else its placeholder. */
	private Widget find(Widget[] slots, int item)
	{
		Widget found = null;
		for (Widget slot : slots)
		{
			if (slot != null && itemManager.canonicalize(slot.getItemId()) == item)
			{
				if (slot.getItemQuantity() > 0)
				{
					return slot;
				}
				found = slot;
			}
		}
		return found;
	}

	private void setTitle()
	{
		final Widget title = client.getWidget(InterfaceID.Bankmain.TITLE);
		if (title == null)
		{
			return;
		}
		if (place.getEntry() != null)
		{
			title.setText(place.getEntry().getName());
		}
		else if (!place.getQuery().isEmpty())
		{
			title.setText("Skills: search results");
		}
		else
		{
			title.setText(place.getSkill() == null ? "Skills" : place.getSkill().getSkill().getName());
		}
	}

	@Subscribe
	public void onWidgetDrag(WidgetDrag event)
	{
		// The items are not where they are in the bank, so dropping one on another would mix up the bank
		if (isShown() && client.getDraggedWidget() != null && client.getDraggedWidget().getId() == InterfaceID.Bankmain.ITEMS)
		{
			client.setDraggedOnWidget(null);
		}
	}

	/** Follows an item that the player drags, and puts it where they let go of it. */
	private void trackDrag()
	{
		final Widget dragged = client.isDraggingWidget() ? client.getDraggedWidget() : null;
		final int item = dragged == null ? -1 : getMaterial(dragged);
		if (item > 0)
		{
			draggedItem = item;
			targetSlot = getSlotAtMouse();
			window.showTarget(place, targetSlot);
			return;
		}
		if (draggedItem > 0)
		{
			final int moved = draggedItem;
			draggedItem = -1;
			window.showTarget(place, -1);
			dirty = true;
			if (dragged == null && layout != null && targetSlot >= 0)
			{
				final int top = BankWindow.headerHeight(place);
				final Integer from = layout.getSlots(top).get(moved);
				if (from != null && (from != targetSlot || !layout.getHeadings().isEmpty()))
				{
					arrangements.move(place, layout, top, moved, targetSlot);
				}
				bankSearch.layoutBank();
			}
		}
	}

	/** @return the item of the layout that the widget shows, or -1 */
	private int getMaterial(Widget widget)
	{
		final boolean inBank = widget.getId() == InterfaceID.Bankmain.ITEMS;
		if (layout == null || widget.getItemId() <= 0 || !inBank && widget.getId() != InterfaceID.Bankmain.UNIVERSE)
		{
			return -1;
		}
		final int item = itemManager.canonicalize(widget.getItemId());
		return layout.getCells().stream().anyMatch(cell -> cell.getItemId() == item) ? item : -1;
	}

	private int getSlotAtMouse()
	{
		final Widget items = client.getWidget(InterfaceID.Bankmain.ITEMS);
		final Point origin = items == null ? null : items.getCanvasLocation();
		final Point mouse = client.getMouseCanvasPosition();
		if (origin == null || mouse == null)
		{
			return -1;
		}
		final int y = mouse.getY() - origin.getY();
		final int top = BankWindow.headerHeight(place);
		return y < top || y >= items.getHeight() ? -1
			: BankLayout.slotAt(mouse.getX() - origin.getX(), y + items.getScrollY(), top);
	}

	@Override
	public void onReset()
	{
		later(() ->
		{
			if (place.getEntry() != null)
			{
				arrangements.reset(place);
				client.setVarcIntValue(VarClientID.BANK_SCROLLPOS, 0);
				bankSearch.layoutBank();
			}
		});
	}

	@Subscribe
	public void onMenuEntryAdded(MenuEntryAdded event)
	{
		if (event.getActionParam1() != InterfaceID.Bankmain.ITEMS || !"Examine".equals(event.getOption())
			|| place.getEntry() == null || !isShown())
		{
			return;
		}
		final int item = itemManager.canonicalize(event.getItemId());
		WikiLinks.addToMenu(client, -1, new WikiLinks.Page(item, itemName.apply(item)));
		final BankEntry maker = index.findMaker(item);
		if (maker != null)
		{
			client.createMenuEntry(-1)
				.setOption("How to make")
				.setTarget(event.getTarget())
				.setType(MenuAction.RUNELITE)
				.onClick(e -> onMaker(maker));
		}
	}

	@Subscribe
	public void onMenuOpened(MenuOpened event)
	{
		final WikiLinks.Page page = searchable && window != null ? window.getLinks().find(client.getMouseCanvasPosition()) : null;
		if (page != null)
		{
			// Above Cancel
			WikiLinks.addToMenu(client, 1, page);
		}
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		if (!isShown())
		{
			return;
		}
		final int component = event.getParam1();
		final boolean option = event.getMenuAction() == MenuAction.CC_OP || event.getMenuAction() == MenuAction.CC_OP_LOW_PRIORITY;
		final StoredPotion potion = option && component == InterfaceID.Bankmain.UNIVERSE && event.getId() <= PotionStorage.WITHDRAW_OPTIONS
			&& window != null ? window.getStoredPotion(event.getParam0()) : null;
		if (potion != null)
		{
			PotionStorage.click(client, event, potion, ownedItems.getPotionKinds());
			return;
		}
		// The tabs of the bank and those of Bank Tags
		final boolean tab = (component == InterfaceID.Bankmain.TABS || component == InterfaceID.Bankmain.ITEMS_CONTAINER)
			&& event.getMenuOption().startsWith("View");
		if (tab || component == InterfaceID.Bankmain.SEARCH || component == InterfaceID.Bankmain.POTIONSTORE_BUTTON)
		{
			// The game or Bank Tags fills the bank after this
			open = false;
			closeSearchInput();
			save();
			dirty = true;
		}
	}

	// ---- The window

	@Subscribe
	public void onClientTick(ClientTick event)
	{
		final Widget infinite = client.getWidget(InterfaceID.Bankmain.INFINITE);
		final Widget universe = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
		if (!active || infinite == null || universe == null)
		{
			searchable = false;
			return;
		}
		if (open && opening && bankTags.getActiveTag() != null)
		{
			// The skills were open last, and this fills the bank with them again
			bankTags.closeBankTag();
			dirty = true;
		}
		opening = false;
		if (open && bankTags.getActiveTag() != null)
		{
			// The player, or another plugin, has opened a tag
			open = false;
			closeSearchInput();
			save();
			dirty = true;
		}

		final Widget buttonParent = BankButton.findParent(infinite, universe);
		if (toggleButton == null || !toggleButton.isCurrent(buttonParent))
		{
			if (toggleButton != null)
			{
				toggleButton.setHidden(true);
			}
			toggleButton = new BankButton(buttonParent, () -> clientThread.invokeLater(this::toggle));
			dirty = true;
		}
		if (window == null || !window.isCurrent(universe))
		{
			if (!ownedItems.isBankKnown())
			{
				// This was turned on while the bank was open
				ownedItems.update(InventoryID.BANK, client.getItemContainer(InventoryID.BANK));
			}
			window = new BankWindow(client, index, ownedItems, itemName, closedSections, universe, this);
			dirty = true;
		}

		final boolean visible = isShown() && !isCovered();
		final Widget items = client.getWidget(InterfaceID.Bankmain.ITEMS);
		final int current = Objects.hash(visible, buttonParent.getWidth(), buttonParent.getHeight(), infinite.getWidth(), infinite.getHeight(), universe.getRelativeX(),
			universe.getRelativeY(), universe.getWidth(), universe.getHeight(), items.getHeight(), items.getScrollY(),
			client.getVarbitValue(VarbitID.BANK_QUANTITY_TYPE), client.getVarbitValue(VarbitID.BANK_REQUESTEDQUANTITY));
		if (visible)
		{
			trackDrag();
			window.trackScroll();
		}
		else
		{
			draggedItem = -1;
		}
		// Drawing it again would move what is being dragged back
		if (draggedItem < 0 && (dirty || current != drawnFor))
		{
			dirty = false;
			drawnFor = current;
			toggleButton.draw(infinite, universe, isShown());
			if (visible)
			{
				window.draw(place, layout, placed, favourites.get());
			}
			else
			{
				window.hide();
			}
		}
		if (visible)
		{
			window.drawSearch(place.getQuery(), searchInput, "Search for something to make (" + config.searchHotkey() + ")");
		}
		searchable = visible;
	}

	/** Whether the bank shows something else on top of the items, such as its menu. */
	private boolean isCovered()
	{
		final Widget container = client.getWidget(InterfaceID.Bankmain.ITEMS_CONTAINER);
		final Widget confirm = client.getWidget(InterfaceID.Bankmain.INCINERATOR_CONFIRM);
		return container == null || container.isHidden() || confirm != null && !confirm.isSelfHidden();
	}

	/**
	 * Never together with a tag, not even while one is being opened. Bank Tags adds everything the bank shows to the layout
	 * of the tag, and saves it.
	 */
	private boolean isShown()
	{
		return active && open && bankTags.getActiveTag() == null && !isPotionStorageOpen();
	}

	private boolean isPotionStorageOpen()
	{
		return client.getVarbitValue(VarbitID.BANK_CURRENTTAB) == TAB_POTION_STORAGE;
	}

	private void toggle()
	{
		if (!active)
		{
			return;
		}
		client.playSoundEffect(SoundEffectID.UI_BOOP);
		if (isShown())
		{
			close();
			return;
		}
		if (isPotionStorageOpen())
		{
			// It stays open on the server, so deposits would go there
			chatMessageManager.queue(QueuedMessage.builder()
				.type(ChatMessageType.GAMEMESSAGE)
				.runeLiteFormattedMessage("Close the potion storage before you open the skills.")
				.build());
			return;
		}
		if (bankTags.getActiveTag() != null)
		{
			bankTags.closeBankTag();
		}
		open = true;
		client.setVarbit(VarbitID.BANK_CURRENTTAB, 0);
		client.setVarcIntValue(VarClientID.BANK_SCROLLPOS, 0);
		save();
		// Also ends the search of the bank
		bankSearch.reset(true);
		dirty = true;
	}

	/** Leaves the skills, which start from the beginning the next time. */
	private void close()
	{
		open = false;
		resetPlace();
		closeSearchInput();
		client.setVarcIntValue(VarClientID.BANK_SCROLLPOS, 0);
		save();
		bankSearch.layoutBank();
		dirty = true;
	}

	private void goTo(BankPlace newPlace)
	{
		if (!isShown() || client.getWidget(InterfaceID.Bankmain.UNIVERSE) == null)
		{
			return;
		}
		final boolean fill = place.getEntry() != null || newPlace.getEntry() != null;
		place = newPlace;
		seen.clear();
		dirty = true;
		save();
		if (fill)
		{
			client.setVarcIntValue(VarClientID.BANK_SCROLLPOS, 0);
			bankSearch.layoutBank();
		}
		else
		{
			setTitle();
		}
	}

	/** One step at a time, and to the items of the bank in the end. */
	private void goBack()
	{
		if (!isShown())
		{
			return;
		}
		client.playSoundEffect(SoundEffectID.UI_BOOP);
		closeSearchInput();
		if (!history.isEmpty())
		{
			goTo(history.pop());
		}
		else if (place.getEntry() != null)
		{
			goTo(place.withEntry(null).withVariant(0));
		}
		else if (!place.getQuery().isEmpty())
		{
			goTo(place.withQuery("").withRow(0));
		}
		else if (place.getSkill() != null)
		{
			goTo(BankPlace.START);
		}
		else
		{
			close();
		}
	}

	// The game is still handling the click when these are called

	@Override
	public void onSkill(GuideSkill skill)
	{
		later(() -> goTo(BankPlace.START.withSkill(skill)));
	}

	@Override
	public void onEntry(BankEntry entry)
	{
		later(() ->
		{
			closeSearchInput();
			history.clear();
			goTo(place.withEntry(entry).withVariant(0));
		});
	}

	@Override
	public void onMaker(BankEntry entry)
	{
		later(() ->
		{
			if (place.getEntry() != null && place.getEntry() != entry)
			{
				history.push(place);
				goTo(place.withEntry(entry).withVariant(0));
			}
		});
	}

	@Override
	public void onVariant(int variant)
	{
		later(() -> goTo(place.withVariant(variant)));
	}

	private void later(Runnable action)
	{
		clientThread.invokeLater(() ->
		{
			if (isShown())
			{
				client.playSoundEffect(SoundEffectID.UI_BOOP);
				action.run();
			}
		});
	}

	@Override
	public void onScroll(int row)
	{
		place = place.withRow(row);
		dirty = true;
	}

	@Override
	public void onWheel(int rows)
	{
		if (place.getEntry() == null && window != null)
		{
			onScroll(Math.max(0, Math.min(place.getRow() + rows, window.getLastRow())));
		}
	}

	@Override
	public void onSection()
	{
		client.playSoundEffect(SoundEffectID.UI_BOOP);
		dirty = true;
	}

	@Override
	public void onFavourite(BankEntry entry)
	{
		later(() ->
		{
			final boolean list = window != null && place.getEntry() == null && place.getQuery().isEmpty() && place.getSkill() != null;
			final int before = list ? window.countFavouriteRows(place.getSkill(), favourites.get()) : 0;
			favourites.toggle(entry);
			if (list && place.getRow() > 0)
			{
				// Keeps what the player clicked under the mouse
				onScroll(Math.max(0, place.getRow() + window.countFavouriteRows(place.getSkill(), favourites.get()) - before));
			}
			dirty = true;
		});
	}

	@Override
	public void onBack()
	{
		clientThread.invokeLater(this::goBack);
	}

	// ---- The search

	@Override
	public void onSearch()
	{
		clientThread.invokeLater(this::openSearch);
	}

	@Override
	public void onClearSearch()
	{
		clientThread.invokeLater(() ->
		{
			closeSearchInput();
			search("");
		});
	}

	private void openSearch()
	{
		if (!searchable || !isShown() || searchInput != null)
		{
			return;
		}
		final String query = place.getQuery();
		final SearchInput input = new SearchInput(chatboxPanelManager, clientThread,
			false,
			() -> clientThread.invokeLater(this::closeSearchInput));
		input.prompt("Type to search for something to make")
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

	private void closeSearchInput()
	{
		final SearchInput input = searchInput;
		searchInput = null;
		if (input != null && chatboxPanelManager.getCurrentInput() == input)
		{
			chatboxPanelManager.close();
		}
	}

	private void search(String value)
	{
		final String query = value.trim().isEmpty() ? "" : value;
		if (!query.equals(place.getQuery()))
		{
			history.clear();
			goTo(place.withQuery(query).withEntry(null).withVariant(0).withRow(0));
		}
	}

	// ---- Other events

	/** What the player has is not the same any more. */
	void redraw()
	{
		dirty = true;
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		if (event.getContainerId() == InventoryID.INV || event.getContainerId() == InventoryID.BANK)
		{
			dirty = true;
		}
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		dirty = true;
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		// Another account
		loaded = false;
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (AdvancedSkillsGuideConfig.GROUP.equals(event.getGroup()) && !isOwnSetting(event.getKey()))
		{
			clientThread.invokeLater(() ->
			{
				dirty = true;
				if (isShown())
				{
					bankSearch.layoutBank();
				}
			});
		}
	}

	private void resetPlace()
	{
		place = BankPlace.START;
		history.clear();
		layout = null;
	}

	private void save()
	{
		final GuideSkill skill = place.getSkill();
		final BankEntry entry = place.getEntry();
		configManager.setRSProfileConfiguration(AdvancedSkillsGuideConfig.GROUP, AdvancedSkillsGuideConfig.BANK_PLACE_KEY,
			String.join(SEPARATOR, Boolean.toString(open), skill == null ? "" : skill.name(), Integer.toString(place.getVariant()),
				entry == null ? "" : entry.getKey()));
	}

	private void load()
	{
		if (loaded)
		{
			return;
		}
		loaded = true;
		open = false;
		resetPlace();
		final String saved = configManager.getRSProfileConfiguration(AdvancedSkillsGuideConfig.GROUP, AdvancedSkillsGuideConfig.BANK_PLACE_KEY);
		final String[] fields = saved == null ? new String[0] : saved.split(SEPARATOR, -1);
		if (!config.bankRemember() || fields.length != 4)
		{
			return;
		}
		open = Boolean.parseBoolean(fields[0]);
		for (GuideSkill skill : GuideSkill.values())
		{
			if (skill.name().equals(fields[1]))
			{
				place = place.withSkill(skill);
			}
		}
		// What can be made may change with updates of the game
		final BankEntry entry = fields[3].isEmpty() ? null : index.get(fields[3]);
		if (entry != null)
		{
			place = place.withSkill(place.getSkill() == null ? entry.getSkill() : place.getSkill()).withEntry(entry)
				.withVariant("1234567890".contains(fields[2]) && !fields[2].isEmpty() ? Integer.parseInt(fields[2]) : 0);
		}
	}
}
