package ru.he3hauka.toolvisuals.client.gui.text;

public enum UiTextStyle {
    REGULAR("Regular"), MENU("Medium"), BRAND("SemiBold");

    public final String face;

    UiTextStyle(String face) {
        this.face=face;
    }
}
