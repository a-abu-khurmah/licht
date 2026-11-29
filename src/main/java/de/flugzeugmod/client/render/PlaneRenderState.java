package de.flugzeugmod.client.render;

import de.flugzeugmod.entity.PlaneType;
import net.minecraft.client.render.entity.state.EntityRenderState;

/**
 * Seit 1.21.2 bekommt der Renderer nicht mehr die Entity selbst, sondern einen
 * "Render-State" mit allen Werten, die er zum Zeichnen braucht.
 */
public class PlaneRenderState extends EntityRenderState {
    public PlaneType planeType = PlaneType.PROPELLER;
    public float yaw;
    public float pitch;
    public float roll;
    public float propellerAngle;
    public float visualTurn;
    public float visualPitch;
    public float throttle;
    public boolean engineRunning;
    public boolean gearDown = true;
    public float wobble;
}
