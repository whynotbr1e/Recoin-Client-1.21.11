package celestial.core;

public final class Theme {
    public final String name;
    public int primary;
    public int secondary;

    public Theme(String name, int primary, int secondary) {
        this.name = name;
        this.primary = primary;
        this.secondary = secondary;
    }

    public int color(int index) {
        return ColorHelper.gradient(primary, secondary, 2800, index);
    }
}
