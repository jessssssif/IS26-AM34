package it.polimi.ingsw.testutil;

/**
 * Test helper for inspecting rendered JavaFX scene graphs.
 *
 * <p>Shared by {@code GuiSceneControllerTest} (single-scene tests) and
 * {@code scenario.FullGameGuiScenarioTest} (full-game walkthrough) so both
 * can assert on the text actually shown to the user without depending on
 * each other.
 */
public final class FxText {

    private FxText() {}

    /** Recursively concatenates the text content of every Label/Text node under {@code root}. */
    public static String collectText(javafx.scene.Node root) {
        StringBuilder sb = new StringBuilder();
        collectTextInto(root, sb);
        return sb.toString();
    }

    private static void collectTextInto(javafx.scene.Node node, StringBuilder sb) {
        if (node instanceof javafx.scene.control.Labeled lbl && lbl.getText() != null) {
            sb.append(lbl.getText()).append(' ');
        } else if (node instanceof javafx.scene.text.Text t && t.getText() != null) {
            sb.append(t.getText()).append(' ');
        }
        if (node instanceof javafx.scene.Parent p) {
            for (javafx.scene.Node child : p.getChildrenUnmodifiable()) {
                collectTextInto(child, sb);
            }
        }
    }
}
