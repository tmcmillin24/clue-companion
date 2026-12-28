package com.cluecompanion;

import static com.cluecompanion.CompanionView.*;
import com.google.inject.Provides;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.ScriptID;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.RuneScapeProfileType;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.worldmap.WorldMapPoint;
import net.runelite.client.ui.overlay.worldmap.WorldMapPointManager;
import net.runelite.client.util.AsyncBufferedImage;
import net.runelite.client.util.ColorUtil;
import net.runelite.client.util.Filepath;
import net.runelite.client.util.Text;
import net.runelite.client.plugins.cluescrolls.clues.item.ItemRequirement;
import net.runelite.client.plugins.cluescrolls.clues.item.SlotLimitationRequirement;

@PluginDescriptor(
    name = "Clue Companion",
    internalName = "clue-companion",
    description = "A companion to Clue Scrolls for Watson, clue capacity and STASH management",
    tags = {"clue", "treasure trails", "watson", "stash", "scroll boxes"}
)
public class ClueCompanionPlugin extends Plugin
{
    private static final Logger LOG = Logger.getLogger(ClueCompanionPlugin.class.getName());
    private static final int STASH_CHART_INIT = 1475;
    private static final int INVENTORY_SLOTS = 28;
    private static final int[] WATSON_BITS = {VarbitID.TRAIL_WATSON_EASY, VarbitID.TRAIL_WATSON_MEDIUM,
        VarbitID.TRAIL_WATSON_HARD, VarbitID.TRAIL_WATSON_ELITE};
    private static final int[] NAILS = {ItemID.NAILS_BRONZE, ItemID.NAILS_IRON, ItemID.NAILS,
        ItemID.NAILS_MITHRIL, ItemID.NAILS_ADAMANT, ItemID.NAILS_RUNE};
    private static final int[] HAMMERS = {ItemID.HAMMER, ItemID.IMCANDO_HAMMER, ItemID.IMCANDO_HAMMER_OFFHAND};
    private static final int[] SAWS = {ItemID.POH_SAW, ItemID.EYEGLO_CRYSTAL_SAW, ItemID.WEARABLE_SAW,
        ItemID.WEARABLE_SAW_OFFHAND};

    @Inject private Client client;
    @Inject private ClientThread clientThread;
    @Inject private ChatMessageManager chatMessages;
    @Inject private ClientToolbar toolbar;
    @Inject private ConfigManager configManager;
    @Inject private CompanionConfig config;
    @Inject private ItemManager itemManager;
    @Inject private OverlayManager overlayManager;
    @Inject private WorldMapPointManager mapManager;
    @Inject private WatsonHoverOverlay hover;
    @Inject private StashNavigationOverlay navigationOverlay;
    private Catalog catalog;
    private CompanionPanel panel;
    private NavigationButton button;
    private AccountData data;
    private long account = -1;
    private RuneScapeProfileType profile;
    private Map<Integer, Integer> inventory;
    private Map<Integer, Integer> inventoryUpdate;
    private Map<Integer, Integer> equipment = Map.of();
    private boolean bankInterfaceLoaded, bankWasOpen, bankSnapshotPending;
    private boolean chartRefresh, chartSession, stashChanged, structureChanged, stashLive, redraw;
    private boolean quest, mimic, atWatson;
    private int construction;
    private int watson = UNKNOWN;
    private final boolean[] minor = new boolean[Tier.ALL.length];
    private final boolean[] major = new boolean[Tier.ALL.length];
    private int stashClick = UNKNOWN, stashClickUntil;
    private Intent deposit, drop, take, withdrawal;
    private RaidClaim raidClaim;
    private Catalog.Unit target;
    private WorldMapPoint marker;
    private final BufferedImage[] scrolls = new BufferedImage[Tier.ALL.length];
    private final BufferedImage[] boxes = new BufferedImage[Tier.ALL.length];
    private final BufferedImage[] caskets = new BufferedImage[Tier.ALL.length];
    private CompanionView lastView;

    @Provides
    CompanionConfig provideConfig(ConfigManager manager)
    {
        return manager.getConfig(CompanionConfig.class);
    }

    @Override
    protected void startUp()
    {
        catalog = new Catalog();
        panel = new CompanionPanel(config, configManager, id -> clientThread.invoke(() -> select(id)),
            (id, planned) -> clientThread.invoke(() -> setBuildPlan(id, planned)));
        CompanionPanel currentPanel = panel;
        AsyncBufferedImage icon = itemManager.getImage(Tier.MASTER.scroll);
        icon.onLoaded(() -> SwingUtilities.invokeLater(() -> {
            if (panel != currentPanel) return;
            currentPanel.setTitleIcon(icon);
            button = NavigationButton.builder().tooltip("Clue Companion").priority(8)
                .icon(icon).panel(currentPanel)
                .build();
            toolbar.addNavigation(button);
        }));
        overlayManager.add(hover);
        overlayManager.add(navigationOverlay);
        publish(new CompanionView());
    }

    @Override
    protected void shutDown()
    {
        if (button != null)
        {
            toolbar.removeNavigation(button);
            button = null;
        }
        panel = null;
        overlayManager.remove(hover);
        overlayManager.remove(navigationOverlay);
        clientThread.invoke(() -> resetSession());
    }

    private void resetSession()
    {
        clearTarget();
        data = null;
        account = -1;
        profile = null;
        inventory = inventoryUpdate = null;
        equipment = Map.of();
        bankInterfaceLoaded = bankWasOpen = bankSnapshotPending = false;
        chartRefresh = chartSession = stashChanged = structureChanged = stashLive = false;
        deposit = drop = take = withdrawal = null;
        raidClaim = null;
        atWatson = false;
        stashClick = UNKNOWN;
        watson = UNKNOWN;
        lastView = null;
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        GameState state = event.getGameState();
        if (state == GameState.LOGIN_SCREEN || state == GameState.LOGIN_SCREEN_AUTHENTICATOR
            || state == GameState.HOPPING || state == GameState.CONNECTION_LOST)
        {
            resetSession();
            publish(new CompanionView());
        }
    }

    @Subscribe
    public void onConfigChanged(ConfigChanged event)
    {
        if (CompanionConfig.GROUP.equals(event.getGroup()) && !event.getKey().startsWith("panelOpen"))
        {
            clientThread.invoke(() -> {
                redraw = true;
                updateMapMarker();
                if (lastView != null)
                {
                    publish(lastView);
                }
            });
        }
    }

    @Subscribe
    public void onItemContainerChanged(ItemContainerChanged event)
    {
        if (event.getContainerId() == InventoryID.INV)
        {
            inventoryUpdate = quantities(event.getItemContainer());
        }
        else if (event.getContainerId() == InventoryID.HH_INV)
        {
            stashChanged = true;
        }
    }

    @Subscribe
    public void onWidgetLoaded(WidgetLoaded event)
    {
        if (event.getGroupId() == InterfaceID.BANKMAIN)
        {
            bankInterfaceLoaded = bankSnapshotPending = true;
        }
        else
        {
            RaidReward raid = RaidReward.forGroup(event.getGroupId());
            if (raid != null) watchRaidClaim(raid);
        }
    }

    private void watchRaidClaim(RaidReward raid)
    {
        Map<Integer, Integer> contents = quantities(client.getItemContainer(raid.container));
        if (contents.keySet().stream().anyMatch(catalog.clueItems::containsKey))
        {
            raidClaim = new RaidClaim(raid, contents, client.getTickCount() + 5);
        }
    }

    @Subscribe
    public void onWidgetClosed(WidgetClosed event)
    {
        if (event.getGroupId() == InterfaceID.BANKMAIN)
        {
            bankInterfaceLoaded = false;
        }
    }

    @Subscribe
    public void onScriptPreFired(ScriptPreFired event)
    {
        if (event.getScriptId() != STASH_CHART_INIT || event.getScriptEvent() == null || data == null)
        {
            return;
        }
        Object[] args = event.getScriptEvent().getArguments();
        if (args != null && args.length == 4 && args[1] instanceof Integer
            && args[2] instanceof Integer && args[3] instanceof Integer)
        {
            data.stashArguments = new int[]{(int) args[1], (int) args[2], (int) args[3]};
            chartRefresh = chartSession = true;
        }
    }

    @Subscribe
    public void onVarbitChanged(VarbitChanged event)
    {
        int varp = event.getVarpId();
        if ((varp >= VarPlayerID.HH_CONSTRUCTED_EASY && varp <= VarPlayerID.HH_CONSTRUCTED_MASTER)
            || varp == VarPlayerID.HH_CONSTRUCTED_BEGINNER)
        {
            structureChanged = true;
        }
    }

    @Subscribe
    public void onMenuOptionClicked(MenuOptionClicked event)
    {
        if (data == null || client.getLocalPlayer() == null)
        {
            return;
        }
        int tick = client.getTickCount();
        int widget = event.getParam1();
        int id = event.getItemId();
        if (id < 0 && event.getWidget() != null)
        {
            id = event.getWidget().getItemId();
        }
        String option = Text.removeTags(event.getMenuOption()).toLowerCase(Locale.ROOT);
        int group = widget >>> 16;
        RaidReward raid = RaidReward.forGroup(group);
        if (raid != null && (event.getMenuAction() == MenuAction.CC_OP || event.getMenuAction() == MenuAction.CC_OP_LOW_PRIORITY)
            && (option.startsWith("take") || option.startsWith("claim") || option.startsWith("collect")
                || option.startsWith("loot") || option.startsWith("withdraw")))
        {
            watchRaidClaim(raid);
        }
        if (group == InterfaceID.BANKMAIN && option.startsWith("withdraw") && catalog.clueItems.containsKey(id))
        {
            withdrawal = new Intent(id, tick + (option.startsWith("withdraw-x") ? 120 : 5), null);
        }
        if (widget == InterfaceID.BankDepositbox.DEPOSIT_INV)
        {
            deposit = new Intent(-1, tick + 5, null);
        }
        else if (widget >>> 16 == InterfaceID.BANK_DEPOSITBOX && option.startsWith("deposit")
            && catalog.clueItems.containsKey(id))
        {
            deposit = new Intent(id, tick + (option.startsWith("deposit-x") ? 120 : 5), null);
        }
        else if (option.equals("drop") && catalog.clueItems.containsKey(id))
        {
            deposit = null;
            drop = new Intent(id, tick + 5, client.getLocalPlayer().getWorldLocation());
        }
        else if (option.equals("take") && isGroundItemOption(event.getMenuAction())
            && catalog.clueItems.containsKey(event.getId()))
        {
            take = new Intent(event.getId(), tick + 50, WorldPoint.fromScene(client.getLocalPlayer().getWorldView(),
                event.getParam0(), event.getParam1(), client.getLocalPlayer().getWorldLocation().getPlane()));
        }
        else if (option.equals("check") && (event.getId() == NpcID.TRAIL_WATSON_PRE_TALK
            || event.getId() == NpcID.TRAIL_WATSON_POST_TALK))
        {
            // Read the same server flags after the response, without depending on dialogue wording.
            redraw = true;
        }

        if (isObjectOption(event.getMenuAction()))
        {
            for (Catalog.Unit unit : catalog.units)
            {
                if (unit.id() == event.getId())
                {
                    stashClick = unit.id();
                    stashClickUntil = tick + 50;
                    break;
                }
            }
        }
    }

    private static boolean isGroundItemOption(MenuAction action)
    {
        switch (action)
        {
            case GROUND_ITEM_FIRST_OPTION: case GROUND_ITEM_SECOND_OPTION: case GROUND_ITEM_THIRD_OPTION:
            case GROUND_ITEM_FOURTH_OPTION: case GROUND_ITEM_FIFTH_OPTION: return true;
            default: return false;
        }
    }

    private static boolean isObjectOption(MenuAction action)
    {
        switch (action)
        {
            case GAME_OBJECT_FIRST_OPTION: case GAME_OBJECT_SECOND_OPTION: case GAME_OBJECT_THIRD_OPTION:
            case GAME_OBJECT_FOURTH_OPTION: case GAME_OBJECT_FIFTH_OPTION: return true;
            default: return false;
        }
    }

    @Subscribe
    public void onChatMessage(ChatMessage event)
    {
        if (data == null || client.getTickCount() > stashClickUntil || stashClick == UNKNOWN)
        {
            return;
        }
        if (event.getType() != ChatMessageType.GAMEMESSAGE && event.getType() != ChatMessageType.SPAM)
        {
            return;
        }
        int state;
        switch (Text.removeTags(event.getMessage()))
        {
            case "You deposit your items into the STASH unit.": state = FILLED; break;
            case "You withdraw your items from the STASH unit.": state = EMPTY; break;
            default: return;
        }
        data.stash.put(stashClick, state);
        data.stashSeen = System.currentTimeMillis();
        stashClick = UNKNOWN;
        data.save();
        redraw = true;
    }

    private Filepath accountDataDirectory()
    {
        try
        {
            return getPluginDirectory();
        }
        catch (IOException ex)
        {
            LOG.log(Level.WARNING, "Unable to access Clue Companion account data directory", ex);
            return null;
        }
    }

    @Subscribe
    public void onGameTick(GameTick event)
    {
        if (client.getGameState() != GameState.LOGGED_IN || client.getLocalPlayer() == null)
        {
            return;
        }
        long currentAccount = client.getAccountHash();
        if (currentAccount == -1 || currentAccount == 0)
        {
            return;
        }
        RuneScapeProfileType currentProfile = RuneScapeProfileType.getCurrent(client);
        if (data == null || currentAccount != account || currentProfile != profile)
        {
            resetSession();
            account = currentAccount;
            profile = currentProfile;
            data = AccountData.load(accountDataDirectory(), account, profile.name());
            for (Tier tier : Tier.ALL)
            {
                scrolls[tier.ordinal()] = itemManager.getImage(tier.scroll);
                boxes[tier.ordinal()] = itemManager.getImage(tier.box);
                caskets[tier.ordinal()] = itemManager.getImage(tier.casket);
            }
            redraw = true;
        }

        readLiveFlags();
        boolean bankOpen = bankInterfaceLoaded || visible(InterfaceID.Bankmain.ITEMS_CONTAINER)
            || visible(InterfaceID.Bankmain.UNIVERSE);
        boolean depositOpen = visible(InterfaceID.BankDepositbox.UNIVERSE);
        int[][] bankBefore = null;
        if (bankOpen)
        {
            bankSnapshotPending |= !bankWasOpen;
            bankBefore = refreshBank();
        }
        refreshInventory(bankOpen, depositOpen, bankBefore);
        redraw |= bankWasOpen != bankOpen;
        bankWasOpen = bankOpen;
        Map<Integer, Integer> worn = quantities(client.getItemContainer(InventoryID.WORN));
        redraw |= !equipment.equals(worn);
        equipment = worn;

        boolean chartOpen = visible(InterfaceID.HideyHoles.UNIVERSE);
        if (chartRefresh || (chartOpen && chartSession && (stashChanged || structureChanged)))
        {
            readStashChart();
        }
        else if ((stashChanged || structureChanged) && stashClick != UNKNOWN
            && client.getTickCount() <= stashClickUntil)
        {
            // The stored chart bit masks are a snapshot. A live script read with zero masks
            // can confirm a filled record in HH_INV, while withdrawal is confirmed by chat.
            int state = readStash(stashClick, new int[3]);
            if (state == FILLED || (structureChanged && state == EMPTY))
            {
                data.stash.put(stashClick, state);
                data.stashSeen = System.currentTimeMillis();
                data.save();
                redraw = true;
            }
        }
        chartRefresh = stashChanged = structureChanged = false;
        chartSession &= chartOpen;
        redraw |= stashLive != chartSession;
        stashLive = chartSession;

        if (target != null && config.clearFilled() && data.stash.getOrDefault(target.id(), UNKNOWN) == FILLED)
        {
            clearTarget();
            redraw = true;
        }
        if (data.buildList.removeIf(id -> {
            int state = data.stash.getOrDefault(id, UNKNOWN);
            return state == EMPTY || state == FILLED;
        }))
        {
            data.save();
            redraw = true;
        }
        if (redraw)
        {
            lastView = createView();
            publish(lastView);
            redraw = false;
        }
        boolean inside = isWatsonHouse(client.getLocalPlayer().getWorldLocation());
        if (inside && !atWatson && config.openAtWatson())
        {
            SwingUtilities.invokeLater(() -> {
                if (button != null && panel != null)
                {
                    toolbar.openPanel(button);
                    panel.focusWatson();
                }
            });
        }
        atWatson = inside;
    }

    // The ground-floor map shows two north wings separated by an outdoor path.
    static boolean isWatsonHouse(WorldPoint tile)
    {
        int x = tile.getX();
        int y = tile.getY();
        return tile.getPlane() == 0 && x >= 1637 && x <= 1653 && y >= 3570 && y <= 3579
            && (y <= 3575 || x <= 1641 || x >= 1649);
    }

    private void readLiveFlags()
    {
        boolean finished = Quest.X_MARKS_THE_SPOT.getState(client) == QuestState.FINISHED;
        boolean mimicUsed = client.getVarbitValue(VarbitID.SCROLL_CASE_MIMIC) == 1;
        int currentConstruction = client.getBoostedSkillLevel(Skill.CONSTRUCTION);
        int mask = 0;
        for (int i = 0; i < WATSON_BITS.length; i++)
        {
            mask |= (client.getVarbitValue(WATSON_BITS[i]) == 1 ? 1 : 0) << i;
        }
        redraw |= quest != finished || mimic != mimicUsed || construction != currentConstruction || watson != mask;
        quest = finished;
        mimic = mimicUsed;
        construction = currentConstruction;
        watson = mask;
        for (Tier tier : Tier.ALL)
        {
            int i = tier.ordinal();
            boolean minorUsed = client.getVarbitValue(tier.minorBit) == 1;
            boolean majorUsed = client.getVarbitValue(tier.majorBit) == 1;
            redraw |= minor[i] != minorUsed || major[i] != majorUsed;
            minor[i] = minorUsed;
            major[i] = majorUsed;
        }
    }

    private void refreshInventory(boolean bankOpen, boolean depositOpen, int[][] bankBefore)
    {
        Map<Integer, Integer> next = inventoryUpdate != null ? inventoryUpdate : readInventory(bankOpen, depositOpen);
        inventoryUpdate = null;
        if (next == null)
        {
            return;
        }
        if (!next.equals(inventory))
        {
            if (inventory != null)
            {
                updateInventory(next, bankOpen, bankBefore);
            }
            inventory = next;
            redraw = true;
        }
    }

    private Map<Integer, Integer> readInventory(boolean bankOpen, boolean depositOpen)
    {
        Map<Integer, Integer> liveInventory = readInventoryContainer();
        if (liveInventory != null)
        {
            return liveInventory;
        }

        // RuneLite can lack an inventory container even while the bank has drawn
        // all 28 backpack slots. The scripts draw empty slots as BLANKOBJECT.
        if (bankOpen)
        {
            Map<Integer, Integer> bankSide = readInventorySlots(InterfaceID.Bankside.ITEMS);
            if (bankSide == null)
            {
                bankSide = readInventorySlots(InterfaceID.Bankside.WORNOPS);
            }
            if (bankSide != null)
            {
                return bankSide;
            }
        }
        if (depositOpen)
        {
            Map<Integer, Integer> depositSide = readInventorySlots(InterfaceID.BankDepositbox.INVENTORY);
            if (depositSide != null)
            {
                return depositSide;
            }
        }
        return readInventorySlots(InterfaceID.Inventory.ITEMS);
    }

    private Map<Integer, Integer> readInventoryContainer()
    {
        ItemContainer container = client.getItemContainer(InventoryID.INV);
        if (container == null)
        {
            return null;
        }
        Item[] contents = container.getItems();
        return contents.length == 0 ? null : quantities(contents);
    }

    private Map<Integer, Integer> readInventorySlots(int widgetId)
    {
        Widget inventoryWidget = client.getWidget(widgetId);
        if (inventoryWidget == null || inventoryWidget.isHidden())
        {
            return null;
        }
        Map<Integer, Integer> result = new HashMap<>();
        for (int slotIndex = 0; slotIndex < INVENTORY_SLOTS; slotIndex++)
        {
            Widget slot = inventoryWidget.getChild(slotIndex);
            if (slot == null)
            {
                return null;
            }
            int id = slot.getItemId();
            int amount = slot.getItemQuantity();
            if (id <= 0 || amount <= 0)
            {
                return null;
            }
            if (id != ItemID.BLANKOBJECT)
            {
                result.merge(id, amount, Integer::sum);
            }
        }
        return result;
    }

    private int[][] refreshBank()
    {
        ItemContainer bank = client.getItemContainer(InventoryID.BANK);
        if (bank == null)
        {
            return null;
        }
        Map<Integer, Integer> contents = quantities(bank);
        if (!bankSnapshotPending && contents.equals(data.bank) && data.deposits.isEmpty())
        {
            return null;
        }
        // A first snapshot or a reopened bank establishes a baseline, not a transfer.
        int[][] before = bankWasOpen && !bankSnapshotPending && data.bankSeen != 0
            ? catalog.counts(data.bank) : null;
        bankSnapshotPending = false;
        data.bank.clear();
        data.bank.putAll(contents);
        data.bankSeen = System.currentTimeMillis();
        data.deposits.clear();
        data.depositsSeen = 0;
        deposit = null;
        data.save();
        redraw = true;
        return before;
    }

    private void updateInventory(Map<Integer, Integer> next, boolean banking, int[][] bankBefore)
    {
        int tick = client.getTickCount();
        long now = System.currentTimeMillis();
        boolean save = data.drops.removeIf(item -> item.expires <= now);
        boolean depositApplied = false;
        boolean dropApplied = false;
        for (Map.Entry<Integer, Integer> entry : inventory.entrySet())
        {
            int id = entry.getKey();
            Tier tier = catalog.clueItems.get(id);
            int removed = entry.getValue() - next.getOrDefault(id, 0);
            if (tier == null || removed <= 0)
            {
                continue;
            }
            if (drop != null && drop.active(id, tick) && drop.point != null)
            {
                long lifetime = id == tier.box ? 180_000L : 3_600_000L;
                data.drops.add(new AccountData.Drop(id, removed, client.getWorld(), drop.point, now + lifetime));
                dropApplied = save = true;
            }
            else if (!banking && deposit != null && deposit.active(id, tick))
            {
                data.deposits.merge(id, removed, Integer::sum);
                data.depositsSeen = now;
                depositApplied = save = true;
            }
        }
        if (depositApplied)
        {
            deposit = null;
        }
        if (dropApplied)
        {
            drop = null;
        }

        int[][] previous = catalog.counts(inventory);
        int[][] present = catalog.counts(next);
        int[][] bank = catalog.counts(data.bank);
        int[][] pending = catalog.counts(data.deposits);
        for (Tier tier : Tier.ALL)
        {
            int i = tier.ordinal();
            int gained = sum(present[i]) - sum(previous[i]);
            if (gained <= 0)
            {
                continue;
            }
            if (wasWithdrawal(tier, next, tick))
            {
                continue;
            }
            // Only suppress gains that are accounted for by an actual bank transfer.
            int bankedDecrease = bankBefore == null ? 0 : Math.max(0, sum(bankBefore[i]) - sum(bank[i]));
            int acquired = gained - bankedDecrease;
            if (acquired <= 0)
            {
                continue;
            }
            String source = acquisitionSource(tier, next, tick);
            int recovered = recoverDrop(tier, next, acquired, tick);
            save |= recovered > 0;
            if (acquired > recovered)
            {
                notifyAcquired(tier, acquired - recovered, sum(present[i]),
                    sum(bank[i]) + sum(pending[i]), pending[i], source);
            }
        }
        if (save)
        {
            data.save();
        }
    }

    private boolean wasWithdrawal(Tier tier, Map<Integer, Integer> next, int tick)
    {
        if (withdrawal == null || !withdrawal.active(withdrawal.id, tick)
            || catalog.clueItems.get(withdrawal.id) != tier
            || next.getOrDefault(withdrawal.id, 0) <= inventory.getOrDefault(withdrawal.id, 0))
        {
            return false;
        }
        withdrawal = null;
        return true;
    }

    private String acquisitionSource(Tier tier, Map<Integer, Integer> next, int tick)
    {
        if (take != null && take.active(take.id, tick) && catalog.clueItems.get(take.id) == tier
            && next.getOrDefault(take.id, 0) > inventory.getOrDefault(take.id, 0))
        {
            return "the ground";
        }
        if (raidClaim != null && tick <= raidClaim.until
            && raidClaim.contents.entrySet().stream().anyMatch(item -> catalog.clueItems.get(item.getKey()) == tier
                && next.getOrDefault(item.getKey(), 0) > inventory.getOrDefault(item.getKey(), 0)))
        {
            return raidClaim.raid.name;
        }
        return null;
    }

    private int recoverDrop(Tier tier, Map<Integer, Integer> next, int gained, int tick)
    {
        if (take == null || !take.active(take.id, tick) || catalog.clueItems.get(take.id) != tier)
        {
            return 0;
        }
        int added = next.getOrDefault(take.id, 0) - inventory.getOrDefault(take.id, 0);
        if (added <= 0)
        {
            return 0;
        }
        int left = Math.min(gained, added);
        int initial = left;
        for (Iterator<AccountData.Drop> iterator = data.drops.iterator(); iterator.hasNext() && left > 0;)
        {
            AccountData.Drop item = iterator.next();
            if (item.id == take.id && item.world == client.getWorld() && item.point.equals(take.point))
            {
                int used = Math.min(left, item.quantity);
                item.quantity -= used;
                left -= used;
                if (item.quantity == 0)
                {
                    iterator.remove();
                }
            }
        }
        take = null;
        return initial - left;
    }

    private void notifyAcquired(Tier tier, int gained, int onYou, int banked, int[] pending, String source)
    {
        int maximum = maximum(tier);
        int held = onYou + banked;
        boolean totalKnown = data.bankSeen != 0 && held <= maximum;
        boolean full = totalKnown && sum(pending) == 0 && held == maximum;
        CompanionConfig.Mode mode = config.notificationMode();
        if (mode == CompanionConfig.Mode.OFF || !tierAlertsEnabled(tier)
            || (mode == CompanionConfig.Mode.CAPACITY && !full))
        {
            return;
        }
        String message = "[Clue Companion] " + tier.name
            + (gained == 1 ? " clue obtained" : " clues obtained ×" + gained)
            + (source == null || "the ground".equals(source) ? "" : " from " + source)
            + " " + (totalKnown ? Integer.toString(held) : "?") + "/" + maximum;
        if (full)
        {
            message += " · Capacity reached!";
        }
        else if (!totalKnown)
        {
            message += data.bankSeen == 0
                ? " · Open your bank for held total."
                : " · Check Watson's statistics board.";
        }
        queueChat(message, tier);
    }

    // RuneLite configuration proxies only dispatch methods declared as config items.
    private boolean tierAlertsEnabled(Tier tier)
    {
        switch (tier)
        {
            case BEGINNER: return config.beginner();
            case EASY: return config.easy();
            case MEDIUM: return config.medium();
            case HARD: return config.hard();
            case ELITE: return config.elite();
            case MASTER: return config.master();
            default: throw new IllegalArgumentException(tier.name());
        }
    }

    private void queueChat(String message, Tier tier)
    {
        QueuedMessage.QueuedMessageBuilder chat = QueuedMessage.builder()
            .type(ChatMessageType.GAMEMESSAGE)
            .value(message);
        if (tier != null && config.colored())
        {
            chat.runeLiteFormattedMessage(ColorUtil.wrapWithColorTag(message, tier.color));
        }
        chatMessages.queue(chat.build());
    }

    private void readStashChart()
    {
        for (Catalog.Unit unit : catalog.units)
        {
            data.stash.put(unit.id(), readStash(unit.id(), data.stashArguments));
        }
        data.stashSeen = System.currentTimeMillis();
        data.save();
        redraw = true;
    }

    private int readStash(int id, int[] args)
    {
        client.runScript(ScriptID.WATSON_STASH_UNIT_CHECK, id, args[0], args[1], args[2]);
        int[] stack = client.getIntStack();
        if (client.getIntStackSize() < 2)
        {
            return UNKNOWN;
        }
        return stack[0] == 0 ? UNBUILT : stack[1] == 1 ? FILLED : EMPTY;
    }

    private CompanionView createView()
    {
        CompanionView view = new CompanionView();
        view.signedIn = true;
        view.buildList = Set.copyOf(data.buildList);
        view.watson = watson;
        view.bankKnown = data.bankSeen != 0;
        view.inventoryKnown = inventory != null;
        view.bankLive = bankWasOpen && view.bankKnown;
        view.stashLive = stashLive;
        view.bankSeen = data.bankSeen;
        view.stashSeen = data.stashSeen;
        view.depositsSeen = data.depositsSeen;
        view.destination = target == null ? UNKNOWN : target.id();
        System.arraycopy(scrolls, 0, view.scrolls, 0, scrolls.length);
        System.arraycopy(boxes, 0, view.boxes, 0, boxes.length);
        System.arraycopy(caskets, 0, view.caskets, 0, caskets.length);

        int[][] has = catalog.counts(inventory == null ? Map.of() : inventory);
        int[][] bank = catalog.counts(data.bank);
        int[][] pending = catalog.counts(data.deposits);
        for (Tier tier : Tier.ALL)
        {
            int i = tier.ordinal();
            ClueRow row = new ClueRow();
            row.invScrolls = has[i][0];
            row.invBoxes = has[i][1];
            row.bankScrolls = bank[i][0] + pending[i][0];
            row.bankBoxes = bank[i][1] + pending[i][1];
            row.deposited = sum(pending[i]);
            row.known = view.bankKnown && inventory != null;
            row.maximum = maximum(tier);
            row.quest = quest;
            row.minor = minor[i];
            row.major = major[i];
            row.mimic = mimic;
            if (!quest)
            {
                row.next.add("Complete X Marks the Spot");
            }
            else
            {
                if (!minor[i]) row.next.add(caseUnlock("Minor", tier.minorCase, tier.minorAt + " completions"));
                if (!major[i]) row.next.add(caseUnlock("Major", tier.majorCase, tier.majorAt + " completions"));
                if (!mimic) row.next.add(caseUnlock("Mimic", ItemID.SCROLL_CASE_MIMIC, "Defeat the Mimic"));
            }
            view.clues.add(row);
        }

        Map<Integer, Integer> onYou = new HashMap<>(inventory == null ? Map.of() : inventory);
        equipment.forEach((id, quantity) -> onYou.merge(id, quantity, Integer::sum));
        Item[] carriedItems = items(onYou);
        Map<Integer, Integer> all = new HashMap<>(onYou);
        data.bank.forEach((id, quantity) -> all.merge(id, quantity, Integer::sum));
        Item[] allItems = items(all);
        for (Catalog.Unit unit : catalog.units)
        {
            int state = data.stash.getOrDefault(unit.id(), UNKNOWN);
            StashRow row = new StashRow(unit, state);
            row.lowLevel = construction < unit.tier.level;
            for (ItemRequirement req : unit.clue.getItemRequirements())
            {
                Ownership status = Ownership.NONE;
                if (state != FILLED && !(req instanceof SlotLimitationRequirement))
                {
                    status = ownership(req.fulfilledBy(carriedItems), req.fulfilledBy(allItems));
                }
                row.equipment.add(new RequirementRow(req.getCollectiveName(client), status));
            }
            if (state == UNBUILT)
            {
                addMaterials(unit.tier, row, onYou, all);
            }
            view.stash.add(row);
        }
        addBuildTotals(view, onYou, all);
        return view;
    }

    private void addBuildTotals(CompanionView view, Map<Integer, Integer> carried, Map<Integer, Integer> all)
    {
        Map<Integer, Integer> planks = new LinkedHashMap<>();
        int builds = 0;
        int goldLeaves = 0;
        for (StashRow row : view.stash)
        {
            if (row.state != UNBUILT || !view.buildList.contains(row.unit.id())) continue;
            builds++;
            planks.merge(row.unit.tier.plank, 2, Integer::sum);
            if (row.unit.tier == Tier.MASTER) goldLeaves++;
        }
        if (builds == 0) return;
        planks.forEach((id, amount) -> view.buildMaterials.add(material(amount + " x "
            + client.getItemDefinition(id).getName().toLowerCase(Locale.ROOT) + "s", amount, carried, all, id)));
        view.buildMaterials.add(new RequirementRow((10 * builds) + " nails (10 of one metal per unit)",
            ownership(nailBuilds(carried) >= builds, nailBuilds(all) >= builds)));
        if (goldLeaves != 0)
        {
            String label = goldLeaves == 1 ? "1 gold leaf" : goldLeaves + " gold leaves";
            view.buildMaterials.add(material(label, goldLeaves, carried, all, ItemID.GOLD_LEAF));
        }
        view.buildMaterials.add(material("1 hammer", 1, carried, all, HAMMERS));
        view.buildMaterials.add(material("1 saw", 1, carried, all, SAWS));
    }

    static int nailBuilds(Map<Integer, Integer> items)
    {
        return Arrays.stream(NAILS).map(id -> items.getOrDefault(id, 0) / 10).sum();
    }

    private void addMaterials(Tier tier, StashRow row, Map<Integer, Integer> carried, Map<Integer, Integer> all)
    {
        String plankName = client.getItemDefinition(tier.plank).getName();
        row.materials.add(material("2 " + plankName.toLowerCase(Locale.ROOT) + "s", 2, carried, all, tier.plank));
        row.materials.add(material("10 nails of one metal", 10, carried, all, NAILS));
        row.materials.add(material("Hammer", 1, carried, all, HAMMERS));
        row.materials.add(material("Saw", 1, carried, all, SAWS));
        if (tier == Tier.MASTER)
        {
            row.materials.add(material("1 gold leaf", 1, carried, all, ItemID.GOLD_LEAF));
        }
    }

    private RequirementRow material(String name, int amount, Map<Integer, Integer> carried,
                                    Map<Integer, Integer> all, int... ids)
    {
        boolean have = Arrays.stream(ids).anyMatch(id -> carried.getOrDefault(id, 0) >= amount);
        boolean banked = Arrays.stream(ids).anyMatch(id -> all.getOrDefault(id, 0) >= amount);
        return new RequirementRow(name, ownership(have, banked));
    }

    private Ownership ownership(boolean onYou, boolean together)
    {
        if (onYou) return Ownership.ON_YOU;
        if (data.bankSeen == 0) return Ownership.UNKNOWN;
        return together ? Ownership.IN_BANK : Ownership.MISSING;
    }

    private String caseUnlock(String label, int id, String requirement)
    {
        if ((inventory != null && inventory.containsKey(id)) || data.bank.containsKey(id))
        {
            return "Use " + label.toLowerCase(Locale.ROOT) + " case · owned";
        }
        return label + " case · " + requirement;
    }

    private int maximum(Tier tier)
    {
        return Tier.capacity(quest, minor[tier.ordinal()], major[tier.ordinal()], mimic);
    }

    private boolean visible(int packedId)
    {
        Widget widget = client.getWidget(packedId);
        return widget != null && !widget.isHidden();
    }

    private static Map<Integer, Integer> quantities(ItemContainer container)
    {
        if (container == null)
        {
            return Collections.emptyMap();
        }
        return quantities(container.getItems());
    }

    private static Map<Integer, Integer> quantities(Item[] contents)
    {
        Map<Integer, Integer> result = new HashMap<>();
        for (Item item : contents)
        {
            if (item.getId() > 0 && item.getId() != ItemID.BLANKOBJECT && item.getQuantity() > 0)
            {
                result.merge(item.getId(), item.getQuantity(), Integer::sum);
            }
        }
        return result;
    }

    private static Item[] items(Map<Integer, Integer> quantities)
    {
        return quantities.entrySet().stream().map(entry -> new Item(entry.getKey(), entry.getValue())).toArray(Item[]::new);
    }

    private static int sum(int[] counts)
    {
        return counts[0] + counts[1];
    }

    private void select(int id)
    {
        if (lastView == null || data == null)
        {
            return;
        }
        if (target != null && target.id() == id)
        {
            clearTarget();
        }
        else
        {
            for (StashRow row : lastView.stash)
            {
                if (row.unit.id() == id && (row.state == EMPTY || row.state == UNBUILT))
                {
                    target = row.unit;
                    updateMapMarker();
                    break;
                }
            }
        }
        lastView = createView();
        publish(lastView);
    }

    private void setBuildPlan(int id, boolean planned)
    {
        if (data == null || !config.buildList()) return;
        boolean changed = planned
            ? data.stash.getOrDefault(id, UNKNOWN) == UNBUILT && data.buildList.add(id)
            : data.buildList.remove(id);
        if (changed)
        {
            data.save();
            lastView = createView();
            publish(lastView);
        }
    }

    private void clearTarget()
    {
        target = null;
        updateMapMarker();
    }

    private void updateMapMarker()
    {
        if (marker != null)
        {
            mapManager.remove(marker);
            marker = null;
        }
        if (target != null && config.worldMap())
        {
            marker = stashMapPoint(target, caskets[target.tier.ordinal()], config.locationLabel());
            mapManager.add(marker);
        }
    }

    static WorldMapPoint stashMapPoint(Catalog.Unit unit, BufferedImage image, boolean showLocation)
    {
        WorldMapPoint point = new WorldMapPoint(unit.mapPoint(), image);
        point.setSnapToEdge(true);
        point.setJumpOnClick(true);
        point.setName(unit.location);
        if (showLocation)
        {
            point.setTooltip(unit.tier.name + " STASH - " + unit.location);
        }
        return point;
    }

    private void publish(CompanionView view)
    {
        CompanionPanel currentPanel = panel;
        if (currentPanel != null) SwingUtilities.invokeLater(() -> currentPanel.showView(view));
    }

    Catalog.Unit target() { return target; }

    BufferedImage sprite(Tier tier) { return caskets[tier.ordinal()]; }

    Tier tierOf(int item) { return catalog == null ? null : catalog.clueItems.get(item); }

    int bankedClues(Tier tier)
    {
        CompanionView view = lastView;
        if (view == null || !view.bankKnown)
        {
            return UNKNOWN;
        }
        ClueRow row = view.clues.get(tier.ordinal());
        return row.bankScrolls + row.bankBoxes;
    }

    int watsonMask() { return watson; }

    private enum RaidReward
    {
        COX(InterfaceID.RAIDS_REWARDS, InventoryID.RAIDS_REWARDS, "Chambers of Xeric"),
        TOB(InterfaceID.TOB_CHESTS, InventoryID.TOB_CHESTS, "Theatre of Blood"),
        TOA(InterfaceID.TOA_CHESTS, InventoryID.TOA_CHESTS, "Tombs of Amascut"),
        TFA(InterfaceID.TFA_CHESTS, InventoryID.TFA_CHESTS, "The Fractured Archive");

        final int group, container;
        final String name;

        RaidReward(int group, int container, String name)
        {
            this.group = group;
            this.container = container;
            this.name = name;
        }

        static RaidReward forGroup(int group)
        {
            for (RaidReward raid : values())
            {
                if (raid.group == group) return raid;
            }
            return null;
        }
    }

    private static final class RaidClaim
    {
        final RaidReward raid;
        final Map<Integer, Integer> contents;
        final int until;

        RaidClaim(RaidReward raid, Map<Integer, Integer> contents, int until)
        {
            this.raid = raid;
            this.contents = contents;
            this.until = until;
        }
    }

    private static final class Intent
    {
        final int id, until;
        final WorldPoint point;

        Intent(int id, int until, WorldPoint point)
        {
            this.id = id;
            this.until = until;
            this.point = point;
        }

        boolean active(int item, int tick)
        {
            return (id == -1 || id == item) && tick <= until;
        }
    }
}
