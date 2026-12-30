package dev.cinder.dropdown.client.ui;

import java.util.List;

/**
 * Pure-Java bridge between the dropdown Config Manager modal and the Kotlin
 * profile store. Lives in the dropdown package so the menu never references
 * Kotlin classes directly (the Java pass compiles before Kotlin).
 */
public interface ConfigsSource {
  /** Snapshot of one stored configuration profile. */
  record Profile(String id, String name, long updated, int accent, int enabledCount, String description) {}

  List<Profile> list();

  String activeId();

  Profile create(String name) throws Exception;

  Profile rename(String id, String name) throws Exception;

  Profile load(String id) throws Exception;

  /** Saves the live settings into a profile; null when there was nothing to save. */
  Profile saveCurrent() throws Exception;

  /** Saves the current live settings as a named snapshot profile without changing the active profile. */
  Profile saveSnapshot(String name) throws Exception;

  Profile duplicate(String id) throws Exception;

  void delete(String id) throws Exception;

  void reset() throws Exception;

  /** Returns the share code for a profile. */
  String export(String id) throws Exception;

  /** Imports a share code and loads it. */
  Profile importAndLoad(String code) throws Exception;
}
