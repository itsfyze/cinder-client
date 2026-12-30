package dev.cinder.visuals;

public final class VehicleFlyModule extends VisualModule {
    public int speed = 20;
    public int verticalSpeed = 10;
    public boolean phase = false;
    public boolean faceLookDirection = true;
    public boolean allVehicles = false;

    @Override public String id() { return "vehicle_fly"; }
}
