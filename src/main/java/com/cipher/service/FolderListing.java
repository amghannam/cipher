package com.cipher.service;

import java.nio.file.Path;
import java.util.List;

/**
 * The contents of a folder at the time it was read.
 *
 * @param folder the folder
 * @param files  the files and folders directly inside it, in no particular order
 */
public record FolderListing(Path folder, List<FileDetails> files) {

    /**
     * Creates a listing that later changes to the list do not affect.
     */
    public FolderListing {
        files = List.copyOf(files);
    }
}
