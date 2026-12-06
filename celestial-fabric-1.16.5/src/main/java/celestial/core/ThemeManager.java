package celestial.core;

import java.util.ArrayList;
import java.util.List;

public final class ThemeManager {
    private final List<Theme> themes = new ArrayList<>();
    private Theme current;
    public final Theme custom = new Theme("Кастомный", 0xFFD5CCEA, 0xFF491F7A);

    public ThemeManager() {
        // Exact 24 themes extracted from celestial.rrvP (Celestial Beta 1.16.5)
        themes.add(new Theme("Фиолетово-голубой", 0xFF5433FF, 0xFF00FFFF));
        themes.add(new Theme("Конфетный", 0xFFFC00FF, 0xFF00DBDE));
        themes.add(new Theme("Сиреневый", 0xFFC8A2C8, 0xFFB93B8F));
        themes.add(new Theme("Мятно-малиновый", 0xFF0ABFBC, 0xFFFC354C));
        themes.add(new Theme("Супермен", 0xFF0099F7, 0xFFF11712));
        themes.add(new Theme("Космос", 0xFFC33764, 0xFF1D2671));
        themes.add(new Theme("Галактика", 0xFF2C3E50, 0xFFFD746C));
        themes.add(new Theme("Аметисто-жёлтый", 0xFF8E43ED, 0xFFF0EC8B));
        themes.add(new Theme("Восход", 0xFFFF5F6D, 0xFFFFC371));
        themes.add(new Theme("Лунада", 0xFF5433FF, 0xFFA5FECB));
        themes.add(new Theme("Пурпурно-морской", 0xFF8360C3, 0xFF2EBF91));
        themes.add(new Theme("Солнечный закат", 0xFFFF4500, 0xFFFFA500));
        themes.add(new Theme("Лунный свет", 0xFFF4E2D8, 0xFFBA5370));
        themes.add(new Theme("Мятный шоколад", 0xFF98FB98, 0xFF4A2C2A));
        themes.add(new Theme("Малиновый смузи", 0xFFFFB6C1, 0xFFFF1493));
        themes.add(new Theme("Эвкалиптовый", 0xFF44D7A8, 0xFF1C7C7D));
        themes.add(new Theme("Обморожение", 0xFF00FFFF, 0xFF2563EB));
        themes.add(new Theme("Холодная ягода", 0xFFD5CCEA, 0xFF491F7A)); // Default index 17
        themes.add(new Theme("Грозовое море", 0xFF4158D0, 0xFF151515));
        themes.add(new Theme("Закатное сияние", 0xFFFF4500, 0xFF1E0E00));
        themes.add(new Theme("Багряный рассвет", 0xFFB3001B, 0xFF0F080F));
        themes.add(new Theme("Малиновый пляж", 0xFF8C001A, 0xFFFF5733));
        themes.add(new Theme("Коралловый", 0xFFFFA07A, 0xFFFF4500));
        themes.add(new Theme("Золотая ночь", 0xFFFFD100, 0xFF202020));
        themes.add(custom);

        current = themes.get(17); // Холодная ягода (exact Celestial default)
    }

    public List<Theme> getThemes() {
        return themes;
    }

    public Theme getCurrent() {
        return current;
    }

    public void setCurrent(Theme theme) {
        if (theme != null) {
            this.current = theme;
        }
    }

    public void setByName(String name) {
        for (Theme t : themes) {
            if (t.name.equalsIgnoreCase(name)) {
                this.current = t;
                return;
            }
        }
    }

    public int accent(int index) {
        return current.color(index);
    }

    public int primary() {
        return current.primary;
    }

    public int secondary() {
        return current.secondary;
    }
}
