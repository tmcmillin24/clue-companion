package com.cluecompanion;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;

@ConfigGroup(CompanionConfig.GROUP)
public interface CompanionConfig extends Config
{
    String GROUP = "cluecompanion";

    enum Mode
    {
        EVERY("Every clue obtained"), CAPACITY("Only on reaching capacity"), OFF("Disabled");

        private final String label;

        Mode(String label) { this.label = label; }

        @Override
        public String toString() { return label; }
    }

    @ConfigSection(name = "General", description = "General settings", position = 0, closedByDefault = false)
    String GENERAL = "general";

    @ConfigItem(keyName = "watson", name = "Show Watson section", description = "Show Watson section", section = GENERAL, position = 0)
    default boolean watson() { return true; }

    @ConfigItem(keyName = "tracker", name = "Show clue tracker", description = "Show clue tracker", section = GENERAL, position = 1)
    default boolean tracker() { return true; }

    @ConfigItem(keyName = "stash", name = "Show STASH units", description = "Show STASH units", section = GENERAL, position = 2)
    default boolean stash() { return true; }

    @ConfigItem(keyName = "timestamps", name = "Show last-seen timestamps", description = "Show last-seen timestamps", section = GENERAL, position = 3)
    default boolean timestamps() { return true; }

    @ConfigSection(name = "Clue tracker", description = "Clue tracker settings", position = 1, closedByDefault = true)
    String CLUES = "clues";

    @ConfigItem(keyName = "slots", name = "Show capacity indicators", description = "Show capacity indicators", section = CLUES, position = 0)
    default boolean slots() { return true; }

    @ConfigItem(keyName = "scrolls", name = "Show scroll and box counts", description = "Show scroll and box counts", section = CLUES, position = 1)
    default boolean scrolls() { return true; }

    @ConfigItem(keyName = "bank", name = "Show inventory and bank breakdown", description = "Show inventory and bank breakdown", section = CLUES, position = 2)
    default boolean bank() { return true; }

    @ConfigItem(keyName = "upgrades", name = "Show capacity upgrade details", description = "Show capacity upgrade details", section = CLUES, position = 3)
    default boolean upgrades() { return true; }

    @ConfigItem(keyName = "collapseEmpty", name = "Collapse empty tiers", description = "Collapse empty tiers", section = CLUES, position = 4)
    default boolean collapseEmpty() { return false; }

    @ConfigItem(keyName = "bankedHover", name = "Show banked count on clue hover",
        description = "Show the banked total for the clue tier when hovering over a clue or scroll box in your inventory",
        section = CLUES, position = 5)
    default boolean bankedHover() { return true; }

    @ConfigSection(name = "Watson", description = "Watson settings", position = 2, closedByDefault = true)
    String WATSONOPTIONS = "watsonOptions";

    @ConfigItem(keyName = "reward", name = "Show master reward banner", description = "Show master reward banner", section = WATSONOPTIONS, position = 0)
    default boolean reward() { return true; }

    @ConfigItem(keyName = "openAtWatson", name = "Open at Watson's house", description = "Open the sidebar when entering Watson's house", section = WATSONOPTIONS, position = 5)
    default boolean openAtWatson() { return true; }

    @ConfigItem(keyName = "watsonStatus", name = "Show Watson status message", description = "Show Watson status message", section = WATSONOPTIONS, position = 1)
    default boolean watsonStatus() { return true; }

    @ConfigItem(keyName = "hover", name = "Show Watson status on clue hover", description = "Show Watson status on clue hover", section = WATSONOPTIONS, position = 2)
    default boolean hover() { return true; }

    @ConfigItem(keyName = "hoverBoxes", name = "Include scroll boxes in Watson hover", description = "Include scroll boxes in Watson hover", section = WATSONOPTIONS, position = 3)
    default boolean hoverBoxes() { return true; }

    @ConfigSection(name = "Chat notifications", description = "Chat notifications settings", position = 3, closedByDefault = true)
    String CHAT = "chat";

    @ConfigItem(keyName = "notificationMode", name = "Clue notifications", description = "Clue notifications", section = CHAT, position = 0)
    default Mode notificationMode() { return Mode.EVERY; }

    @ConfigItem(keyName = "colored", name = "Use tier-colored chat messages", description = "Use tier-colored chat messages", section = CHAT, position = 1)
    default boolean colored() { return true; }

    @ConfigItem(keyName = "beginner", name = "Notify for Beginner", description = "Notify for Beginner", section = CHAT, position = 2)
    default boolean beginner() { return true; }

    @ConfigItem(keyName = "easy", name = "Notify for Easy", description = "Notify for Easy", section = CHAT, position = 3)
    default boolean easy() { return true; }

    @ConfigItem(keyName = "medium", name = "Notify for Medium", description = "Notify for Medium", section = CHAT, position = 4)
    default boolean medium() { return true; }

    @ConfigItem(keyName = "hard", name = "Notify for Hard", description = "Notify for Hard", section = CHAT, position = 5)
    default boolean hard() { return true; }

    @ConfigItem(keyName = "elite", name = "Notify for Elite", description = "Notify for Elite", section = CHAT, position = 6)
    default boolean elite() { return true; }

    @ConfigItem(keyName = "master", name = "Notify for Master", description = "Notify for Master", section = CHAT, position = 7)
    default boolean master() { return true; }

    @ConfigSection(name = "STASH units", description = "STASH units settings", position = 4, closedByDefault = true)
    String STASHOPTIONS = "stashOptions";

    @ConfigItem(keyName = "filled", name = "Show filled units", description = "Show filled units", section = STASHOPTIONS, position = 0)
    default boolean filled() { return true; }

    @ConfigItem(keyName = "empty", name = "Show empty units", description = "Show empty units", section = STASHOPTIONS, position = 1)
    default boolean empty() { return true; }

    @ConfigItem(keyName = "unbuilt", name = "Show unbuilt units", description = "Show unbuilt units", section = STASHOPTIONS, position = 2)
    default boolean unbuilt() { return true; }

    @ConfigItem(keyName = "unknown", name = "Show unknown units", description = "Show unknown units", section = STASHOPTIONS, position = 3)
    default boolean unknown() { return true; }

    @ConfigItem(keyName = "items", name = "Show required equipment", description = "Show required equipment", section = STASHOPTIONS, position = 4)
    default boolean items() { return true; }

    @ConfigItem(keyName = "materials", name = "Show construction materials", description = "Show construction materials", section = STASHOPTIONS, position = 5)
    default boolean materials() { return true; }

    @ConfigItem(keyName = "ownership", name = "Show item ownership indicators", description = "Show item ownership indicators", section = STASHOPTIONS, position = 6)
    default boolean ownership() { return true; }

    @ConfigItem(keyName = "buildList", name = "Show STASH build list",
        description = "Show the build list and the option to add unbuilt units", section = STASHOPTIONS, position = 7)
    default boolean buildList() { return true; }

    @ConfigSection(name = "STASH navigation", description = "STASH navigation settings", position = 5, closedByDefault = true)
    String NAVIGATION = "navigation";

    @ConfigItem(keyName = "worldMap", name = "Show world map marker", description = "Show world map marker", section = NAVIGATION, position = 0)
    default boolean worldMap() { return true; }

    @ConfigItem(keyName = "minimap", name = "Show minimap marker", description = "Show minimap marker", section = NAVIGATION, position = 1)
    default boolean minimap() { return true; }

    @ConfigItem(keyName = "highlight", name = "Highlight selected STASH nearby", description = "Highlight selected STASH nearby", section = NAVIGATION, position = 2)
    default boolean highlight() { return true; }

    @ConfigItem(keyName = "locationLabel", name = "Show location label", description = "Show location label", section = NAVIGATION, position = 3)
    default boolean locationLabel() { return true; }

    @ConfigItem(keyName = "clearFilled", name = "Clear selection once filled", description = "Clear selection once filled", section = NAVIGATION, position = 4)
    default boolean clearFilled() { return true; }

    @ConfigItem(keyName = "distance", name = "Highlight distance in tiles", description = "Highlight distance in tiles", section = NAVIGATION, position = 5)
    @Range(min = 5, max = 25)
    default int distance() { return 15; }
}
