package com.cipher.ui;

/**
 * The collaborators that most screens need.
 *
 * @param operations the gateway to background operations
 * @param settings   the settings in effect
 * @param dialogs    the modal dialogs of the main window
 */
public record InterfaceContext(OperationCenter operations, SettingsModel settings, Dialogs dialogs) {
}
