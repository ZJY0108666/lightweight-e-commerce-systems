package com.ec.platform.health;

public enum HealthGoal {

    FAT_LOSS("减脂"),
    BALANCED("均衡"),
    MUSCLE_GAIN("增肌"),
    SUGAR_CONTROL("控糖");

    private final String label;

    HealthGoal(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
