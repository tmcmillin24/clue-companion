# Clue Companion development

A companion to RuneLite's built-in Clue Scrolls plugin. The sidebar tracks Watson, clue capacity and STASH units. The plugin reads client data and adds local overlays and chat messages.

## Run in IntelliJ IDEA

1. Extract the ZIP and open the `clue-companion` folder in IntelliJ IDEA. Open the folder containing `build.gradle` and import it as a Gradle project.
2. In **Settings → Build, Execution, Deployment → Build Tools → Gradle**, use the **Gradle wrapper** and select **JDK 17 or 21** as the **Gradle JVM**. IntelliJ can download Eclipse Temurin from the JVM picker. The project targets Java 11 bytecode.
3. Let Gradle sync. In the **Gradle** tool window, run the task named **run**. You can also open the IDEA terminal and use the commands below.
4. In the development RuneLite client, open the **Jagex Account** sidebar panel, select **Add Jagex Account**, complete the browser sign-in, select your character and click **Play Now**. See [RuneLite's current developer account instructions](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts).
5. In RuneLite **Configuration**, look up **Clue Companion** and enable it if needed. Open the scroll icon in the sidebar. Search for Clue Companion in RuneLite Configuration to change its settings.
6. Open your regular bank. Visit Watson and open the STASH noticeboard, or use a STASH chart in a player-owned house. These interactions supply the offline snapshots you can use away from the bank or chart.

```bash
./gradlew build
./gradlew run
```

On Windows, use `gradlew.bat build` and `gradlew.bat run`. If you prefer a permanent green Run button, create a **Gradle** run configuration for this project with **Tasks** set to `run`. Stop and rerun the development client after source changes.

RuneLite dependencies are pinned to **1.13.10**. If a subsequent RuneLite release is needed for the live game, IntelliJ can run `run -PruneLiteVersion=latest.release` after rebuilding. Check STASH catalog compatibility before changing the pinned version in the project.

## Sidebar

Click **Watson**, **Clue tracker** or **STASH units** to open or close a section. The sidebar remembers these three choices across launches. The clue tracker starts with six compact rows. Open a tier for scroll and box totals, inventory and bank counts, and capacity upgrades. Capacity upgrades are visible as soon as a tier is expanded. Watson has four hand-in tiles and a single reward banner when all four have been submitted. The sidebar opens when you enter Watson's house. To configure Clue Companion, search for it in RuneLite’s Plugins settings.

Open a STASH tier to see built-but-empty units ordered by gear on you, banked gear, and missing gear. Any known empty or unbuilt unit can be marked. Check **Add to build list** on an unbuilt unit to see combined construction totals and the required fill gear for each unit under **STASH units → Build list**. Use a unit’s pin to show it on the map, or its X to remove it from the list. The list is saved per character and removes a unit when the plugin confirms it was built. The casket stays on the world map edge when the selected location is off-screen in the same map area. Click it or use **Focus on** to center the world map.

## In-game acceptance checklist

| Test | Steps and expected result |
| --- | --- |
| Fresh account without the quest | Log in to an account without **X Marks the Spot**. Before opening its bank, the sidebar requests a bank sync. Open it and verify all six maxima are **1**. The capacity details show boxes locked and the quest as the next unlock. |
| Quest and mixed maxima | Use an account that completed the quest and used different cases by tier. Compare all six maxima with Watson's Treasure Trail Statistics board. Expand several tier cards to verify the quest, minor, major and Mimic contributions. |
| Bank on open | Leave a clue in the bank. Empty your inventory and restart RuneLite, then open the bank without moving items. Verify the banked count and held total populate. Repeat while carrying a clue. The tracker reads the rendered bank-side inventory when RuneLite has no inventory container. |
| Shared limit | Hold an opened clue and four boxes in a tier with five slots. Split them between bank and inventory. Check **1 scroll, 4 boxes, 5/5** and five gold dashes. Move the same boxes between containers and confirm the total stays at five. |
| Unused case | Inspect capacity with an eligible case in inventory, then bank it. Capacity stays the same in both places. Use it and check that the relevant tier gains one slot. When available, test the Mimic case across all six tiers. |
| Single deposit | With a confirmed bank snapshot, use a deposit box to deposit one scroll or a single box from a stack. Check the inventory count, provisional bank amount, deposited label and unchanged combined count. Open the bank and check the deposited label clears without a second increment. |
| Deposit inventory | Take multiple clue tiers to a deposit box and use **Deposit inventory**. Confirm each tier separately. Also try **Deposit-X** with a partial stack. Cancel a Deposit-X prompt and verify the plugin records no deposit. |
| Drop and recover | Drop an opened scroll and a box in separate tests. The held amount decreases and the bank amount stays the same. Pick them back up on the same world and tile and verify the recovered clues do not produce a new acquisition message. |
| Account isolation | On character A, sync bank and STASH. Log out and switch to character B. Verify B sees B's snapshots or the missing-data prompts. Return to A, then restart RuneLite and verify A's snapshots and timestamps return. |
| Watson | Use **Check** to compare the four tiles with Watson. Hand in an opened clue and hover it, another clue, or a box. Check the solid and outlined squares in easy, medium, hard and elite order. Submit all four with master capacity full, then free a slot and claim the reward. Check that the four tiles merge into the reward banner when all four are held and return when claimed. Walk out and re-enter Watson’s house to check the automatic sidebar opening. Repeat with a banked master and spare master capacity. |
| STASH sync and materials | Open the chart or board and verify examples of filled, empty and unbuilt units. Try a mixed stack of nails totaling 10, then a stack of 10 of one metal. Test a valid alternate item and a player below Construction level. Reopen the chart after a build to refresh all units. |
| STASH navigation | Locate an empty or unbuilt unit. Open the world map and pan away. Click the casket at the map edge to center it on the unit. Approach the unit and check the minimap casket and object outline. Try an underground unit in its applicable map area. |
| Build list | Open an unbuilt unit, check **Add to build list**, and confirm its materials and locator appear under **Build list**. Switch characters, return, and confirm the entry persists on the original character. Turn off **Show STASH build list** and verify the list, the add checkbox, and the build count disappear. Turn it on and confirm the saved entry returns. Build the unit and verify its entry disappears after the plugin confirms the new status. |
| Chat and settings | Receive a new clue while skilling, pick one up from the floor, and claim one from a raid reward chest. Check that each inventory acquisition announces once in **Every clue obtained** mode. A reward chest is named when the inventory gain matches the observed raid rewards. Box conversion, withdrawal and hopping should stay quiet. Test **Only on reaching capacity**, disable a tier, and toggle a sidebar section. |

## Data and verification limits

- The plugin uses current game flags for consumed cases and Watson. A collection-log entry or completion threshold never grants capacity. The log and Watson's statistics board are in-game cross-checks. The plugin does not parse either screen or display completion totals.
- Held totals cover **your inventory and personal bank**. Death's Office, gravestones and other item retrieval services can also matter to the game limit. Those inventories are outside this version's tracking. Stale bank information is dated and provisional deposits are labeled until bank reconciliation.
- Chat notifications show the tier’s held count and maximum, for example **Easy clue obtained 3/5**. Open your bank once to read the held total. Ground drops first count when collected. Recovery detection matches plugin-observed drops by item, account, world and tile within the item's despawn window. Opposite transfers occurring in the same tick can make an inventory delta ambiguous.
- STASH status uses the chart's three script arguments and the RuneLite client script. Reopen the chart if you built or filled a unit while the plugin was inactive. The OSRS Wiki documents an incorrect filled status for Brittle Isle in the in-game board. Live map drawing and underground placement depend on the active map area.
- Account data is stored locally in `~/.runelite/plugin-data/clue-companion`. General plugin settings are managed by RuneLite.
- Java compilation and an offline catalog and capacity smoke check were performed against RuneLite 1.13.10. Login, event ordering, game scripts against a live character, overlays and Jagex authentication still need the acceptance checks above.

## References

- [RuneLite example-plugin](https://github.com/runelite/example-plugin)
- [RuneLite 1.13.10 source](https://github.com/runelite/runelite/tree/runelite-parent-1.13.10)
- [RuneLite STASH chart scripts](https://github.com/runelite/cs2-scripts)
- [OSRS Wiki — Treasure Trails](https://oldschool.runescape.wiki/w/Treasure_Trails)
- [OSRS Wiki — Scroll cases](https://oldschool.runescape.wiki/w/Scroll_case)
- [OSRS Wiki — Watson](https://oldschool.runescape.wiki/w/Watson)
- [OSRS Wiki — STASH](https://oldschool.runescape.wiki/w/STASH)
