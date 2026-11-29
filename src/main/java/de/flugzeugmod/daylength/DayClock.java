package de.flugzeugmod.daylength;

/**
 * Rechnet aus, wie schnell die Uhrzeit laufen soll.
 * <p>
 * Minecraft zählt die Uhrzeit pro Tick um 1 hoch (Tag = 12000, Nacht = 12000 Ticks = je 10 Minuten).
 * Wir prüfen jeden Tick, ob die Zeit genau um 1 weitergelaufen ist, und ersetzen diesen Schritt durch
 * unseren eigenen (z. B. 0,25 für einen 4-mal so langen Tag). Sprünge durch Schlafen oder /time set
 * sowie eine angehaltene Zeit (doDaylightCycle aus) werden nicht angefasst.
 * Dieselbe Klasse läuft auf Server und Client, damit die Sonne nicht ruckelt.
 */
public class DayClock {
    public static final float DEFAULT_MINUTES = 10f;

    private float dayMinutes = DEFAULT_MINUTES;
    private float nightMinutes = DEFAULT_MINUTES;
    private double accumulator;
    private Long lastTime;

    public void set(float day, float night) {
        this.dayMinutes = day;
        this.nightMinutes = night;
    }

    public float dayMinutes() {
        return dayMinutes;
    }

    public float nightMinutes() {
        return nightMinutes;
    }

    public boolean isDefault() {
        return dayMinutes == DEFAULT_MINUTES && nightMinutes == DEFAULT_MINUTES;
    }

    public void reset() {
        set(DEFAULT_MINUTES, DEFAULT_MINUTES);
        accumulator = 0;
        lastTime = null;
    }

    /** Ticks Uhrzeit pro Spieltick an dieser Stelle des Tages. */
    private double rate(long timeOfDay) {
        boolean day = Math.floorMod(timeOfDay, 24000L) < 12000L;
        return DEFAULT_MINUTES / (day ? dayMinutes : nightMinutes);
    }

    /**
     * Bekommt die aktuelle Uhrzeit und gibt die Uhrzeit zurück, die gesetzt werden soll
     * (oder dieselbe Zahl, wenn nichts zu tun ist).
     */
    public long adjust(long now) {
        if (lastTime != null && now == lastTime + 1 && !isDefault()) {
            accumulator += rate(lastTime);
            long whole = (long) Math.floor(accumulator);
            accumulator -= whole;
            now = lastTime + whole;
        }
        lastTime = now;
        return now;
    }
}
