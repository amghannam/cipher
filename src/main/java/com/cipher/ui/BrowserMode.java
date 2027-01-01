package com.cipher.ui;

import com.cipher.container.ContainerEngine;

import java.util.Locale;

/**
 * What the user can select in the file browser.
 */
enum BrowserMode {

    /**
     * One or more files of any type.
     */
    FILES("Add files", "Add files", "This folder is empty."),

    /**
     * A single folder.
     */
    FOLDER("Select a folder", "Select folder", "There are no folders in here."),

    /**
     * A single container.
     */
    CONTAINER("Select a container", "Open container", "There are no containers in this folder.");

    private final String title;
    private final String action;
    private final String emptyText;

    BrowserMode(String title, String action, String emptyText) {
        this.title = title;
        this.action = action;
        this.emptyText = emptyText;
    }

    /**
     * Returns the heading of the dialog.
     *
     * @return the title
     */
    String title() {
        return title;
    }

    /**
     * Returns the label of the confirming button.
     *
     * @return the label
     */
    String action() {
        return action;
    }

    /**
     * Returns the text shown when a folder has nothing to offer.
     *
     * @return the text
     */
    String emptyText() {
        return emptyText;
    }

    /**
     * Returns whether an entry is relevant. Folders always are, because they lead to other entries.
     *
     * @param entry    the entry
     * @param allTypes whether to include files that do not have the expected extension
     * @return {@code true} if the entry should be listed
     */
    boolean lists(FolderEntry entry, boolean allTypes) {
        return entry.folder() || switch (this) {
            case FILES -> true;
            case FOLDER -> false;
            case CONTAINER -> allTypes
                    || entry.name().toLowerCase(Locale.ROOT).endsWith(ContainerEngine.FILE_EXTENSION);
        };
    }
}
