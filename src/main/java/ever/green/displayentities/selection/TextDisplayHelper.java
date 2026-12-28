package ever.green.displayentities.selection;

import ever.green.displayentities.DisplayEntities;
import ever.green.displayentities.SoundUtil;
import ever.green.displayentities.UtilsString;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.TextDialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Raw text persistence, line-by-line chat auto-fill UI, and multiline Paper Dialog editor for TextDisplays.
 */
public final class TextDisplayHelper {

    public static final NamespacedKey RAW_TEXT_KEY = new NamespacedKey("evergreendisplayentities", "raw_text");

    private static final TextColor BRAND = TextColor.color(0x48ab76);
    private static final TextColor ACCENT = TextColor.color(0x7db597);

    private TextDisplayHelper() {}

    /**
     * Returns the editable raw text (with real newlines). Uses stored PDC raw_text if available,
     * falling back to Legacy &-serialized Component text for older existing TextDisplays.
     */
    @NotNull
    public static String getRawText(@NotNull TextDisplay td) {
        String stored = td.getPersistentDataContainer().get(RAW_TEXT_KEY, PersistentDataType.STRING);
        if (stored != null) {
            return stored.replace("\r\n", "\n").replace("\r", "\n");
        }
        Component comp = td.text();
        if (comp == null) return "";
        String serialized = LegacyComponentSerializer.builder()
                .character('&')
                .hexColors()
                .useUnusualXRepeatedCharacterHexFormat()
                .build()
                .serialize(comp);
        // Convert &x&R&R&G&G&B&B back to friendly &#RRGGBB
        serialized = convertLegacyHexToShort(serialized);
        return serialized.replace("\r\n", "\n").replace("\r", "\n");
    }

    private static String convertLegacyHexToShort(String input) {
        if (input == null || !input.contains("&x")) return input == null ? "" : input;
        return input.replaceAll("&x&([0-9a-fA-F])&([0-9a-fA-F])&([0-9a-fA-F])&([0-9a-fA-F])&([0-9a-fA-F])&([0-9a-fA-F])", "&#$1$2$3$4$5$6");
    }

    @NotNull
    public static List<String> getLines(@NotNull TextDisplay td) {
        String raw = getRawText(td);
        if (raw.isEmpty()) return new ArrayList<>();
        return new ArrayList<>(Arrays.asList(raw.split("\n", -1)));
    }

    /**
     * Applies raw text (accepting either literal \n or real newlines), persists it in PDC,
     * and optionally records an Undo snapshot.
     */
    public static void setText(@Nullable Player player, @NotNull TextDisplay td, @Nullable String rawInput, boolean recordUndo) {
        String normalized = rawInput == null ? "" : rawInput.replace("\r\n", "\n").replace("\r", "\n").replace("\\n", "\n");
        Runnable apply = () -> {
            td.getPersistentDataContainer().set(RAW_TEXT_KEY, PersistentDataType.STRING, normalized);
            td.text(UtilsString.toDisplayComponent(normalized));
        };
        if (recordUndo && player != null) {
            EditHistoryManager.recordModify(player, "Edit Text", List.of(td), apply);
        } else {
            apply.run();
        }
    }

    public static void setLines(@NotNull Player player, @NotNull TextDisplay td, @NotNull List<String> lines, @NotNull String undoLabel) {
        String joined = String.join("\n", lines);
        EditHistoryManager.recordModify(player, undoLabel, List.of(td), () -> {
            td.getPersistentDataContainer().set(RAW_TEXT_KEY, PersistentDataType.STRING, joined);
            td.text(UtilsString.toDisplayComponent(joined));
        });
    }

    /**
     * Sends the clickable line-by-line auto-fill view to chat.
     */
    public static void sendInteractiveLines(@NotNull Player player, @NotNull TextDisplay td) {
        List<String> lines = getLines(td);
        player.sendMessage(Component.empty());
        player.sendMessage(Component.text("» ", NamedTextColor.DARK_GRAY)
                .append(Component.text("Text Display Lines ", BRAND))
                .append(Component.text("(" + lines.size() + ")", NamedTextColor.GRAY)));

        if (lines.isEmpty()) {
            player.sendMessage(Component.text("  (empty)", NamedTextColor.DARK_GRAY));
        } else {
            for (int i = 0; i < lines.size(); i++) {
                int num = i + 1;
                String rawLine = lines.get(i);
                Component preview = rawLine.isEmpty()
                        ? Component.text("(blank)", NamedTextColor.DARK_GRAY)
                        : UtilsString.toDisplayComponent(rawLine);

                Component editBtn = Component.text("[Edit]", ACCENT)
                        .clickEvent(ClickEvent.suggestCommand("/de setline " + num + " " + rawLine))
                        .hoverEvent(HoverEvent.showText(Component.text("Click to auto-fill line " + num + " in chat", NamedTextColor.GRAY)));

                Component insertBtn = Component.text("[+]", NamedTextColor.YELLOW)
                        .clickEvent(ClickEvent.suggestCommand("/de insertline " + num + " "))
                        .hoverEvent(HoverEvent.showText(Component.text("Insert a new line before line " + num, NamedTextColor.GRAY)));

                Component delBtn = Component.text("[✕]", NamedTextColor.RED)
                        .clickEvent(ClickEvent.runCommand("/de delline " + num))
                        .hoverEvent(HoverEvent.showText(Component.text("Delete line " + num + " (undoable)", NamedTextColor.GRAY)));

                player.sendMessage(
                        Component.text(" [" + num + "] ", NamedTextColor.DARK_GRAY)
                                .append(preview)
                                .append(Component.text("  "))
                                .append(editBtn)
                                .append(Component.text(" "))
                                .append(insertBtn)
                                .append(Component.text(" "))
                                .append(delBtn)
                );
            }
        }

        String rawAllInline = getRawText(td).replace("\n", "\\n");
        Component addBtn = Component.text("[+ Add Line]", NamedTextColor.GREEN)
                .clickEvent(ClickEvent.suggestCommand("/de addline "))
                .hoverEvent(HoverEvent.showText(Component.text("Append a new line at the bottom", NamedTextColor.GRAY)));

        Component editAllBtn = Component.text("[Edit All in Chat]", ACCENT)
                .clickEvent(ClickEvent.suggestCommand("/de settext " + rawAllInline))
                .hoverEvent(HoverEvent.showText(Component.text("Auto-fill full text in chat", NamedTextColor.GRAY)));

        Component popupBtn = Component.text("[Popup Editor]", NamedTextColor.AQUA)
                .clickEvent(ClickEvent.runCommand("/de texteditor"))
                .hoverEvent(HoverEvent.showText(Component.text("Open pre-filled multiline popup editor", NamedTextColor.GRAY)));

        player.sendMessage(Component.text(" ")
                .append(addBtn)
                .append(Component.text("  "))
                .append(editAllBtn)
                .append(Component.text("  "))
                .append(popupBtn));
    }

    /**
     * Opens Paper's native multiline Dialog pre-filled with the TextDisplay's current raw text.
     */
    public static void openEditDialog(@NotNull Player player, @NotNull TextDisplay td, @Nullable Editor refreshMode) {
        String currentRaw = getRawText(td);
        TextDialogInput textInput = DialogInput.text("de_text", Component.text("Text (supports &, &#RRGGBB, :emojis:, and multiple lines)"))
                .width(320)
                .maxLength(1024)
                .multiline(TextDialogInput.MultilineOptions.create(12, 120))
                .initial(currentRaw)
                .build();

        Dialog dialog = Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(Component.text("Edit Text Display", BRAND))
                        .canCloseWithEscape(true)
                        .inputs(List.of(textInput))
                        .build()
                )
                .type(DialogType.confirmation(
                        ActionButton.builder(Component.text("Save", NamedTextColor.GREEN))
                                .action(DialogAction.customClick(
                                        (view, audience) -> {
                                            if (!(audience instanceof Player p)) return;
                                            String submitted = view.getText("de_text");
                                            Bukkit.getScheduler().runTask(DisplayEntities.get(), () -> {
                                                if (!p.isOnline() || p.isDead()) return;
                                                if (!td.isValid() || !SelectionManager.isWithinEditRange(p, td)
                                                        || !SelectionManager.canEditHere(p, td.getLocation())) {
                                                    p.sendMessage("§cCannot edit that Text Display (out of range or untrusted).");
                                                    SoundUtil.playSoundNo(p);
                                                    return;
                                                }
                                                setText(p, td, submitted == null ? "" : submitted, true);
                                                SoundUtil.playSoundUIClick(p);
                                                if (refreshMode != null && SelectionManager.isOneditor(p)) {
                                                    refreshMode.setup(p);
                                                }
                                                p.sendMessage("§8» §x§4§8§a§b§7§6Updated Text Display.");
                                            });
                                        },
                                        ClickCallback.Options.builder().uses(1).build()
                                ))
                                .build(),
                        ActionButton.builder(Component.text("Cancel", NamedTextColor.RED))
                                .action(DialogAction.customClick(
                                        (view, audience) -> {
                                            if (!(audience instanceof Player p)) return;
                                            Bukkit.getScheduler().runTask(DisplayEntities.get(), () -> {
                                                if (p.isOnline() && !p.isDead() && refreshMode != null && SelectionManager.isOneditor(p)) {
                                                    refreshMode.setup(p);
                                                }
                                            });
                                        },
                                        ClickCallback.Options.builder().uses(1).build()
                                ))
                                .build()
                ))
        );
        player.showDialog(dialog);
    }
}
