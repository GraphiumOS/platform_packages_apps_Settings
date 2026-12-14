/*
 * Copyright (C) 2026 GraphiumOS
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.settings.homepage;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Shared reader and dismissal persistence for {@code /system_ext/etc/graphium/whats_new.txt}.
 *
 * <p>The file format starts with {@code id: <release>} followed by one {@code - } line per item.
 * Dismissing hides the top-level entry until the {@code id:} changes on a newer release.
 */
final class WhatsNewCard {

    static final String NOTES_FILE = "/system_ext/etc/graphium/whats_new.txt";
    private static final String PREFS = "whats_new";
    private static final String KEY_DISMISSED_ID = "dismissed_id";
    private static final String ID_PREFIX = "id:";
    private static final String BULLET_PREFIX = "- ";

    static final class ReleaseNotes {
        @NonNull final String id;
        @NonNull final List<String> items;

        ReleaseNotes(@NonNull String id, @NonNull List<String> items) {
            this.id = id;
            this.items = Collections.unmodifiableList(items);
        }
    }

    private WhatsNewCard() {}

    @Nullable
    static ReleaseNotes readNotes() {
        final File file = new File(NOTES_FILE);
        if (!file.isFile()) {
            return null;
        }
        String id = null;
        final List<String> notes = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.startsWith(ID_PREFIX)) {
                    id = line.substring(ID_PREFIX.length()).trim();
                } else if (line.startsWith(BULLET_PREFIX)) {
                    final String note = line.substring(BULLET_PREFIX.length()).trim();
                    if (!note.isEmpty()) {
                        notes.add(note);
                    }
                } else if (!line.isEmpty() && id != null) {
                    notes.add(line);
                }
            }
        } catch (IOException e) {
            return null;
        }
        if (TextUtils.isEmpty(id) || notes.isEmpty()) {
            return null;
        }
        return new ReleaseNotes(id, notes);
    }

    static boolean isDismissed(@NonNull Context context, @NonNull String id) {
        return id.equals(prefs(context).getString(KEY_DISMISSED_ID, null));
    }

    static void dismiss(@NonNull Context context, @NonNull String id) {
        prefs(context).edit().putString(KEY_DISMISSED_ID, id).apply();
    }

    static boolean shouldShowEntry(@NonNull Context context) {
        final ReleaseNotes notes = readNotes();
        return notes != null && !isDismissed(context, notes.id);
    }

    private static SharedPreferences prefs(@NonNull Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
