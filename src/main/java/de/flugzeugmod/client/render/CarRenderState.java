package de.flugzeugmod.client.render;

import net.minecraft.client.render.entity.state.EntityRenderState;

/** Alle Werte, die der Auto-Renderer zum Zeichnen braucht. */
public class CarRenderState extends EntityRenderState {
    public float yaw;
    public float lean;
    public float wheelAngle;
    public float steer;
    public float wobble;
    public float wheelie;
    public float pivotZ;
}
