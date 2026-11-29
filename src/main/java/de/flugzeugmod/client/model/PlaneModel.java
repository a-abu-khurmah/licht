package de.flugzeugmod.client.model;

import de.flugzeugmod.client.render.PlaneRenderState;
import de.flugzeugmod.entity.PlaneType;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.util.math.MathHelper;

/** Gemeinsames Modell für alle Flugzeugtypen – bewegt Propeller, Ruder, Flamme und Fahrwerk. */
public class PlaneModel extends EntityModel<PlaneRenderState> {
    private final ModelPart propeller;
    private final ModelPart propellerLeft;
    private final ModelPart propellerRight;
    private final ModelPart flame;
    private final ModelPart elevator;
    private final ModelPart rudder;
    private final ModelPart aileronLeft;
    private final ModelPart aileronRight;
    private final ModelPart gear;

    public PlaneModel(ModelPart root) {
        super(root, RenderLayers::entityTranslucent); // halbtransparente Scheiben
        this.propeller = root.getChild("propeller");
        this.propellerLeft = root.getChild("propeller_left");
        this.propellerRight = root.getChild("propeller_right");
        this.flame = root.getChild("flame");
        this.elevator = root.getChild("elevator");
        this.rudder = root.getChild("rudder");
        this.aileronLeft = root.getChild("aileron_left");
        this.aileronRight = root.getChild("aileron_right");
        this.gear = root.getChild("gear");
    }

    @Override
    public void setAngles(PlaneRenderState state) {
        super.setAngles(state);

        propeller.roll = state.propellerAngle;
        propellerLeft.roll = state.propellerAngle;
        propellerRight.roll = -state.propellerAngle;

        rudder.yaw = -state.visualTurn * 0.45f;
        elevator.pitch = state.visualPitch * 0.4f;
        aileronLeft.pitch = state.visualTurn * 0.4f;
        aileronRight.pitch = -state.visualTurn * 0.4f;

        flame.visible = state.engineRunning && state.throttle > 0.2f;
        float flicker = 0.85f + 0.15f * MathHelper.sin(state.age * 2.1f);
        flame.zScale = (0.4f + state.throttle) * flicker;
        flame.xScale = 0.7f + 0.3f * state.throttle;
        flame.yScale = flame.xScale;

        gear.visible = state.gearDown || state.planeType != PlaneType.JET;
    }
}
