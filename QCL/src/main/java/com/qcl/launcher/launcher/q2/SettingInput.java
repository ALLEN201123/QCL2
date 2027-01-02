package com.qcl.launcher.launcher.q2;

import android.widget.EditText;

/** Keep transient or overlong numeric edits out of a version/global settings file. */
public final class SettingInput {
    private SettingInput() {}

    public static int number(EditText field, int min, int max) {
        String value = field.getText().toString();
        if (value.isEmpty()) {
            field.setError(null);
            return -1;
        }
        try {
            int parsed = Integer.parseInt(value);
            if (parsed >= min && parsed <= max) {
                field.setError(null);
                return parsed;
            }
        } catch (NumberFormatException ignored) {}
        field.setError(min + " – " + max);
        return -1;
    }
}
