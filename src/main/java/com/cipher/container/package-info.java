/**
 * The {@code .cph} container format: its public header, encrypted manifest, and encrypted contents.
 *
 * <p>Classes in this package read from and write to streams. They treat every value they read as untrusted and never
 * touch the filesystem. The binary layout is specified in {@code docs/CONTAINER_FORMAT.md}, which must change together
 * with this package.
 */
package com.cipher.container;
