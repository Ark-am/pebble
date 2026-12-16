package com.arkam.companion;

import android.os.Bundle;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class PrivacyActivity extends Screen {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        bar("Privacy policy");
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                getResources().openRawResource(R.raw.privacy), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("# ")) heading(line.substring(2));
                else if (!line.isEmpty()) paragraph(line);
            }
            add(action(R.drawable.outside, "Read the policy online", true, () ->
                    open("https://ark-am.com/ark-companion/privacy.html")), 22);
        } catch (IOException error) {
            paragraph("Contact Ark-am LLC at contact@ark-am.com for the privacy policy.");
        }
    }
}
