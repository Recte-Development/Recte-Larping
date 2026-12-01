package cc.recte.forge.guiworld;

/** Whether entities are being drawn into the world, as opposed to into a screen such as the inventory's preview. */
public final class WorldPass {
    private static boolean drawing;

    private WorldPass() {
    }

    public static boolean isDrawing() {
        return drawing;
    }

    public static void setDrawing(boolean drawing) {
        WorldPass.drawing = drawing;
    }
}
