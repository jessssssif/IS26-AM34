package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.match.PlayerState;
import it.polimi.ingsw.shared.match.view.CardView;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.util.Duration;

import java.net.URL;
import java.util.*;

/**
 * Renders the right-side player panels. Layout per panel (top → bottom):
 *  1. Header: totem icon + nickname (compact).
 *  2. Resources block: food and prestige shown LARGE in a tinted
 *     sub-panel — these are the two numbers players track most.
 *  3. Characters cascade: one parent row per type with the total
 *     count, plus indented detail rows that fill in as the player
 *     collects cards (inventor icons, hunter meal/total, shaman
 *     stars, constructor discount, picker discount).
 *  4. Buildings cascade: one row per owned building, name first
 *     (BuildingName is the rule reference), cost+PP in dim text.
 */
class PlayerPanelRenderer {

    // ── Per-character extra (from CardView.extras())
    //
    // From the server-side CharacterCard subclasses:
    //   HUNTER       → "meal" = "true"/"false"
    //   SHAMAN       → "stars" = int as string
    //   CONSTRUCTOR  → "discount", "endGamePP"
    //   INVENTOR     → "icon" = BREAD|BOAT|WEAPON|HOOK|NECKLACE|BOWL|ROPE|DOLL|FLUTE|LEATHER
    //   PICKER, ARTIST → no extras specific to the type
    //
    // Picker discount on Sustentance is 3 per card and stacks
    // (each Picker reduces the food owed by 3); the per-card value
    // is not on the wire, so we display the per-card constant.
    private static final int PICKER_DISCOUNT_EACH = 3;
    private static final String ARROW_DOWN = "▼";
    private static final String ARROW_RIGHT = "►";


    private final ClientMatchModel model;

    PlayerPanelRenderer(ClientMatchModel model) {
        this.model = model;
    }

    // ── Public API ─────────────────────────────────────────────────────────────


    /**
     * Creates a custom collapsible section composed of:
     * a clickable header (arrow + optional icon + title)
     * and a content container that can be expanded or collapsed.
     * The visibility and managed state of the content wrapper
     * are synchronized so hidden sections do not occupy layout space.
     *
     * @param title section title
     * @param content content node to show or hide
     * @return collapsible section container
     */
    private VBox createCollapsibleSection(String title, ImageView icon, Node content) {
        VBox section = new VBox(2);
        section.setPadding(new Insets(2, 0, 2, 0));

        HBox header = new HBox(6);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(2, 0, 2, 4));
        header.setStyle("-fx-background-color: transparent; -fx-cursor: hand;");

        Label arrowLabel = new Label(ARROW_RIGHT);
        arrowLabel.setStyle("-fx-text-fill: #c8a050; -fx-font-size: 10; -fx-font-weight: bold;");

        Label titleLabel = new Label(title);
        titleLabel.setStyle("-fx-text-fill: #d0d0d0; -fx-font-size: 11;");

        header.getChildren().add(arrowLabel);
        if (icon != null) header.getChildren().add(icon);
        header.getChildren().add(titleLabel);

        VBox contentWrapper = new VBox(content);
        contentWrapper.setManaged(false);
        contentWrapper.setVisible(false);
        contentWrapper.setStyle("-fx-padding: 0 0 0 12;");

        header.setOnMouseClicked(e -> {
            boolean isExpanded = contentWrapper.isVisible();
            arrowLabel.setText(isExpanded ? ARROW_RIGHT : ARROW_DOWN);
            contentWrapper.setVisible(!isExpanded);
            contentWrapper.setManaged(!isExpanded);
        });

        section.getChildren().addAll(header, contentWrapper);
        return section;
    }

    /**
     * Overload of {@link #createCollapsibleSection(String, ImageView, Node)}
     * without a leading icon, used for the buildings section.
     *
     * @param title   section title
     * @param content content node to show or hide
     * @return collapsible section container
     */
    private VBox createCollapsibleSection(String title, Node content) {
        VBox section = new VBox(2);
        section.setPadding(new Insets(2, 0, 2, 0));


        // Header (arrow + title)
        HBox header = new HBox(6);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(2, 0, 2, 4));
        header.setStyle("-fx-background-color: transparent; -fx-cursor: hand;");


        Label arrowLabel = new Label(ARROW_RIGHT);
        arrowLabel.setStyle("-fx-text-fill: #c8a050; -fx-font-size: 10; -fx-font-weight: bold;");


        Label titleLabel = new Label(title);
        titleLabel.setStyle("-fx-text-fill: #e8d8b0; -fx-font-size: 11; -fx-font-weight: bold;");


        header.getChildren().addAll(arrowLabel, titleLabel);


        // The content is wrapped inside a separate VBox so it can be hidden
        VBox contentWrapper = new VBox(content);
        contentWrapper.setManaged(false);
        contentWrapper.setVisible(false);
        contentWrapper.setStyle("-fx-padding: 0 0 0 12;");


        // Behavior when clicking the header
        header.setOnMouseClicked(e -> {
            boolean isExpanded = contentWrapper.isVisible();
            arrowLabel.setText(isExpanded ? ARROW_RIGHT : ARROW_DOWN);
            contentWrapper.setVisible(!isExpanded);
            contentWrapper.setManaged(!isExpanded);
        });


        section.getChildren().addAll(header, contentWrapper);
        return section;
    }


    /**
     * Renders and refreshes all player panels shown in the sidebar.
     * Players are sorted so the local player is always displayed first.
     *
     * @param playerPanelsBox container where panels are inserted
     * @param me local player nickname
     * @param currentActor current active player nickname
     */


    void renderPlayerPanels(VBox playerPanelsBox, String me, String currentActor) {
        playerPanelsBox.getChildren().clear();
        List<PlayerState> players = new ArrayList<>(model.getAllPlayerStates());
        players.sort((a, b) -> {
            if (a.getNickname().equalsIgnoreCase(me)) return -1;
            if (b.getNickname().equalsIgnoreCase(me)) return 1;
            return 0;
        });
        for (PlayerState ps : players)
            playerPanelsBox.getChildren().add(buildPlayerPanel(ps, me, currentActor));
    }

    // ── Per-player panel ───────────────────────────────────────────────────────


    /**
     * Builds the complete visual panel for a single player.
     * - The panel includes: header, resources, characters and buildings sections.
     * - Visual styling changes depending on whether the player is:
     * local, active, or disconnected.
     */


    private Node buildPlayerPanel(PlayerState ps, String me, String currentActor) {
        boolean isSelf  = ps.getNickname().equalsIgnoreCase(me);
        boolean isActor = ps.getNickname().equalsIgnoreCase(currentActor);
        boolean offline = model.getDisconnectedPlayers().contains(ps.getNickname());

        VBox panel = new VBox(6);
        panel.setStyle(
                "-fx-background-color: " + (isSelf ? "#3a150a" : "#2a1008") + ";"
                + "-fx-padding: 8 10;"
                + "-fx-border-color: " + (isActor ? "#d4a820" : "#4a2010") + ";"
                + "-fx-border-width: 2;"
                + "-fx-border-radius: 3;");

        panel.getChildren().add(buildHeader(ps, isSelf, offline));
        panel.getChildren().add(buildResourcesBlock(ps, isSelf));
        panel.getChildren().add(buildCharactersSection(ps));
        panel.getChildren().add(buildBuildingsSection(ps));
        return panel;
    }

    // ── 1. Header (totem + name) ───────────────────────────────────────────────

    /**
     * Builds the compact header section containing:
     * player totem icon and nickname.
     *
     * @param ps player state
     * @param isSelf true if local player
     * @param offline true if disconnected
     * @return header node
     */
    private HBox buildHeader(PlayerState ps, boolean isSelf, boolean offline) {
        HBox header = new HBox(6);
        header.setAlignment(Pos.CENTER_LEFT);

        ImageView totem = totemImageView(ps.getColor());
        if (totem != null) header.getChildren().add(totem);

        Label nameL = new Label(
                ps.getNickname() + (isSelf ? " (YOU)" : "") + (offline ? " ⚡" : ""));
        nameL.setStyle("-fx-text-fill: " + (offline ? "#777" : "#ffffff")
                + "; -fx-font-weight: bold; -fx-font-size: 13;");
        HBox.setHgrow(nameL, Priority.ALWAYS);
        header.getChildren().add(nameL);
        return header;
    }

    // ── 2. Resources block (food + prestige, LARGE) ────────────────────────────

    /**
     * Builds the highlighted resources area displaying:
     * food and prestige values.
     *
     * @param ps player state
     * @param isSelf true if local player
     * @return resources block
     */
    private HBox buildResourcesBlock(PlayerState ps, boolean isSelf) {
        HBox box = new HBox(8);
        box.setAlignment(Pos.CENTER_LEFT);
        // Self panel uses a lighter tint; other players get the darker
        // shade so YOU stands out at a glance.
        String bg = isSelf ? "#5a2a14" : "#1a0a04";
        box.setStyle("-fx-background-color: " + bg + ";"
                   + "-fx-padding: 8 10;"
                   + "-fx-background-radius: 5;"
                   + "-fx-border-color: #6a3a10; -fx-border-width: 1;"
                   + "-fx-border-radius: 5;");
        box.getChildren().add(bigResource("icon_food.png",
                String.valueOf(ps.getFood()), "#ffd078"));
        box.getChildren().add(bigResource("icon_prestige.png",
                String.valueOf(ps.getPrestige()), "#a4c8ff"));
        return box;
    }

    /**
     * Creates a large visual resource cell with icon and numeric value.
     *
     * @param iconFile icon file name
     * @param value displayed numeric value
     * @param valueColor text color
     * @return resource node
     */

    private HBox bigResource(String iconFile, String value, String valueColor) {
        HBox cell = new HBox(6);
        cell.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(cell, Priority.ALWAYS);
        ImageView iv = GameImageLoader.loadIcon(iconFile, 28);
        if (iv != null) cell.getChildren().add(iv);
        Label val = new Label(value);
        val.setStyle("-fx-text-fill: " + valueColor
                   + "; -fx-font-weight: bold; -fx-font-size: 22;");
        cell.getChildren().add(val);
        return cell;
    }

    // ── 3. Characters cascade ──────────────────────────────────────────────────

    /**
     * Builds the expandable characters section.
     * Character cards are grouped by type and each type has a collapsible detail area.
     *
     * @param ps player state
     * @return characters section
     */

    private VBox buildCharactersSection(PlayerState ps) {
        List<CardView> characters = collectByKind(ps, "CHARACTER");
        VBox section = new VBox(4);
        section.setPadding(new Insets(4, 0, 0, 0));
        section.getChildren().add(sectionTitle("Characters (" + characters.size() + ")"));


        // Collect cards grouped by type
        Map<String, List<CardView>> byType = new LinkedHashMap<>();
        for (String t : List.of("HUNTER", "SHAMAN", "INVENTOR", "CONSTRUCTOR", "ARTIST", "PICKER")) {
            byType.put(t, new ArrayList<>());
        }
        for (CardView c : ps.getCollectedCards()) {
            if (!"CHARACTER".equals(c.kind())) continue;
            String name = c.name() == null ? "" : c.name().toUpperCase(Locale.ROOT);
            for (String t : byType.keySet()) {
                if (name.startsWith(t)) {
                    byType.get(t).add(c);
                    break;
                }
            }
        }


        for (Map.Entry<String, List<CardView>> e : byType.entrySet()) {
            String type = e.getKey();
            List<CardView> cards = e.getValue();
            int count = cards.size();
            if (count == 0) continue;

            ImageView icon = GameImageLoader.loadIcon(iconForCharacterType(type), 14);

            if ("INVENTOR".equals(type)) {
                Node inventorIcons = buildInventorIconRow(cards);
                Node inventorContent = inventorIcons != null ? inventorIcons : new Label("-");
                VBox collapsible = createCollapsibleSection("INVENTOR x" + count, icon, inventorContent);
                section.getChildren().add(collapsible);
            } else {
                String detail = inlineCharacterDetail(type, cards);
                String text = type + " x" + count + (detail.isEmpty() ? "" : " (" + detail + ")");
                section.getChildren().add(makeCharacterRow(icon, text));
            }
        }
        return section;
    }

    /**
     * Builds a single non-collapsible character-type summary row: an
     * optional type icon followed by a wrapped label (e.g.
     * {@code "HUNTER x2 (1 meal)"}), with a tooltip echoing the full text for
     * truncated displays.
     *
     * @param icon the type icon, or {@code null} if not resolved
     * @param text the summary text to display
     * @return the assembled row node
     */
    private static HBox makeCharacterRow(ImageView icon, String text) {
        HBox row = new HBox(6);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(1, 0, 1, 4));
        Label lbl = new Label(text);
        lbl.setStyle("-fx-text-fill: #d0d0d0; -fx-font-size: 11;");
        lbl.setWrapText(true);
        lbl.setMaxWidth(Double.MAX_VALUE);
        lbl.setTooltip(new Tooltip(text));
        HBox.setHgrow(lbl, Priority.ALWAYS);
        if (icon != null) row.getChildren().add(icon);
        row.getChildren().add(lbl);
        return row;
    }

    /**
     * Builds a vertical list of inventor icons extracted from the provided cards.
     * Icons are grouped by type and displayed with an image, name,
     * and a quantity indicator when multiple occurrences are present.
     *
     * @param cards the list of inventor cards to analyze
     * @return a JavaFX Node containing the grouped inventor icons,
     *         or {@code null} if no valid icons are found
     */
    private Node buildInventorIconRow(List<CardView> cards) {
        Map<String, Long> byIcon = new LinkedHashMap<>();
        for (CardView c : cards) {
            String icon = extra(c, "icon");
            if (icon == null || icon.isBlank()) continue;
            byIcon.merge(icon.toUpperCase(Locale.ROOT), 1L, Long::sum);
        }
        if (byIcon.isEmpty()) return null;

        VBox container = new VBox(4);
        container.setAlignment(Pos.CENTER_LEFT);
        for (Map.Entry<String, Long> e : byIcon.entrySet()) {
            String iconName = e.getKey(); // e.g. "BREAD", "BOAT"
            long qty = e.getValue();

            // Try to load the image from Inventor_Icon folder
            HBox row = new HBox(6);
            row.setAlignment(Pos.CENTER_LEFT);

           Label dash = new Label("-");
           dash.setStyle("-fx-text-fill: #e8d8b0; -fx-font-size: 11;");
           row.getChildren().add(dash);

           // Icon (16px)
            URL url = getClass().getResource("/images/Inventor_Icon/InventorIcon_" + iconName + ".png");

            if (url != null) {
                ImageView iv = new ImageView(GameImageLoader.image(url));
                iv.setFitHeight(16);
                iv.setPreserveRatio(true);
                row.getChildren().add(iv);
            }

            //Icon Name
            Label nameLabel = new Label(iconName.toLowerCase(Locale.ROOT));
            nameLabel.setStyle("-fx-text-fill: #e8d8b0; -fx-font-size: 11;");
            row.getChildren().add(nameLabel);


            if (qty > 1) {
                Label countLbl = new Label("x" + qty);
                countLbl.setStyle("-fx-text-fill: #c8a050; -fx-font-size: 9; -fx-font-weight: bold;");
                row.getChildren().add(countLbl);
            }

            container.getChildren().add(row);
        }
        return container;
    }


    /** Returns the inline detail summary for a given character type, or empty string. */
    private static String inlineCharacterDetail(String type, List<CardView> cards) {
        switch (type) {
            case "HUNTER": {
                long meal = cards.stream()
                        .filter(c -> "true".equalsIgnoreCase(extra(c, "meal")))
                        .count();
                return meal + " meal";
            }
            case "SHAMAN": {
                int stars = cards.stream()
                        .mapToInt(c -> parseIntOrZero(extra(c, "stars")))
                        .sum();
                return stars + " stars";
            }
            case "INVENTOR":
                return "";
            case "CONSTRUCTOR": {
                int disc = cards.stream()
                        .mapToInt(c -> parseIntOrZero(extra(c, "discount"))).sum();
                int endPP = cards.stream()
                        .mapToInt(c -> parseIntOrZero(extra(c, "endGamePP"))).sum();
                StringBuilder sb = new StringBuilder();
                if (disc > 0) sb.append("-").append(disc).append(" food");
                if (endPP > 0) {
                    if (!sb.isEmpty()) sb.append(", ");
                    sb.append("+").append(endPP).append(" PP end");
                }
                return sb.toString();
            }
            case "PICKER": {
                int total = cards.size() * PICKER_DISCOUNT_EACH;
                return "-" + total + " food at sustentance";
            }
            case "ARTIST":
            default:
                return "";
        }
    }

    // ── 4. Buildings cascade ───────────────────────────────────────────────────
    /**
     * Builds the expandable buildings section.
     *
     * @param ps player state
     * @return buildings section
     */

    private VBox buildBuildingsSection(PlayerState ps) {
        List<CardView> buildings = collectByKind(ps, "BUILDING");
        VBox section = new VBox(2);
        section.setPadding(new Insets(4, 0, 0, 0));
        section.getChildren().add(sectionTitle("Buildings (" + buildings.size() + ")"));


        VBox content = new VBox(4);
        content.setStyle("-fx-background-color: #2a1508; -fx-padding: 2 0 2 4;");
        if (buildings.isEmpty()) {
            Label none = new Label("- (none)");
            none.setStyle("-fx-text-fill: #888; -fx-font-size: 10; -fx-font-style: italic;");
            content.getChildren().add(none);
        } else {
            for (CardView b : buildings) {
                content.getChildren().add(buildBuildingRow(b));
            }
        }

        VBox collapsible = createCollapsibleSection("Buildings (" + buildings.size() + ")", content);
        section.getChildren().add(collapsible);
        return section;
    }

    /**
     * Builds a single visual row representing a building card.
     * The row may include:
     * name, cost, prestige points and tooltip effect.
     *
     * @param b building card
     * @return building row node
     */

    private Node buildBuildingRow(CardView b) {
        HBox row = new HBox(4);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(1, 0, 1, 4));

        Label name = new Label("• " + b.name());
        name.setStyle("-fx-text-fill: #c8e0b0; -fx-font-size: 11; -fx-font-weight: bold;");
        row.getChildren().add(name);


        Map<String, String> ex = b.extras() == null ? Map.of() : b.extras();
        String cost   = ex.get("cost");
        String basePP = ex.get("basePrestige");
        StringBuilder badge = new StringBuilder();
        if (cost != null) badge.append("cost ").append(cost);
        if (basePP != null) {
            if (!badge.isEmpty()) badge.append(" / ");
            badge.append("PP ").append(basePP);
        }

        if (!badge.isEmpty()) {
            Label info = new Label(" (" + badge + ")");
            info.setStyle("-fx-text-fill: #999; -fx-font-size: 10; -fx-font-style: italic;");
            info.setWrapText(true);
            info.setMaxWidth(Double.MAX_VALUE);
            row.getChildren().add(info);
        }

        String effect = ex.get("effect");
        if (effect != null && !effect.isBlank()) {
            Tooltip tp = new Tooltip(effect);
            tp.setShowDelay(Duration.millis(200));
            Tooltip.install(row, tp);
        }
        return row;
    }

    // ── Shared helpers ─────────────────────────────────────────────────────────

    private Label sectionTitle(String text) {
        Label l = new Label(text);
        l.setStyle("-fx-text-fill: #c8a050; -fx-font-size: 11; -fx-font-weight: bold;"
                 + "-fx-border-color: #6a3a10; -fx-border-width: 1 0 0 0;"
                 + "-fx-padding: 3 0 2 0;");
        l.setMaxWidth(Double.MAX_VALUE);
        return l;
    }

    /** Returns every card in {@code ps}'s collection whose {@link CardView#kind()} matches {@code kind} (case-insensitive). */
    private static List<CardView> collectByKind(PlayerState ps, String kind) {
        List<CardView> out = new ArrayList<>();
        for (CardView c : ps.getCollectedCards()) {
            if (kind.equalsIgnoreCase(c.kind())) out.add(c);
        }
        return out;
    }

    /** Returns {@code c.extras().get(key)}, or {@code null} if {@code c} or its extras map is {@code null}. */
    private static String extra(CardView c, String key) {
        if (c == null || c.extras() == null) return null;
        return c.extras().get(key);
    }

    /** Parses {@code s} as a trimmed integer, returning 0 on {@code null} or a non-numeric value. */
    private static int parseIntOrZero(String s) {
        if (s == null) return 0;
        try { return Integer.parseInt(s.trim()); }
        catch (NumberFormatException ex) { return 0; }
    }

    /** Maps a character-card type name (e.g. {@code "HUNTER"}) to its icon file name; falls back to a generic star icon. */
    private static String iconForCharacterType(String type) {
        return switch (type) {
            case "HUNTER"      -> "icon_hunter.png";
            case "SHAMAN"      -> "icon_shaman.png";
            case "INVENTOR"    -> "icon_inventor.png";
            case "CONSTRUCTOR" -> "icon_builder.png";
            case "ARTIST"      -> "icon_artist.png";
            case "PICKER"      -> "icon_gatherer.png";
            default            -> "icon_star.png";
        };
    }

    /**
     * Loads the totem image for {@code color} from {@code /images/Totem/}.
     *
     * @param color the player's totem colour, or {@code null} if not yet assigned
     * @return a 22px-high {@link ImageView}, or {@code null} if {@code color}
     *         is {@code null} or no matching image resource exists
     */
    private ImageView totemImageView(String color) {
        if (color == null) return null;
        URL url = getClass().getResource("/images/Totem/totem_" + color.toLowerCase() + ".png");
        if (url == null) return null;
        ImageView iv = new ImageView(GameImageLoader.image(url));
        iv.setFitHeight(22);
        iv.setPreserveRatio(true);
        return iv;
    }
}
