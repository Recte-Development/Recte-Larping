package cc.recte.fabric.guiworld;

/** What the GUI state mixin adds to {@code GuiRenderState}. */
public interface GuiRenderStateAccess {
    /** How many strata the frame's GUI state has started, the current one included. */
    int recte$guiworld$strataCount();
}
