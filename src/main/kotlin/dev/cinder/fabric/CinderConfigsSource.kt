package dev.cinder.fabric

import dev.cinder.dropdown.client.ui.ConfigsSource

/**
 * Bridges the dropdown Config Manager modal to the Kotlin profile store. The
 * dropdown's Java pass cannot reference Kotlin classes directly, so this
 * adapter is handed to the menu as the pure-Java [ConfigsSource].
 */
internal class CinderConfigsSource(private val profiles: CinderProfiles) : ConfigsSource {
    override fun list(): List<ConfigsSource.Profile> =
        profiles.list().map { ConfigsSource.Profile(it.id, it.name, it.updated, it.accent, it.enabledCount, it.description) }

    override fun activeId(): String? = profiles.activeId

    override fun create(name: String): ConfigsSource.Profile {
        val created = profiles.create(name)
        return ConfigsSource.Profile(created.id, created.name, created.updated, created.accent, created.enabledCount, created.description)
    }

    override fun rename(id: String, name: String): ConfigsSource.Profile {
        val renamed = profiles.rename(id, name)
        return ConfigsSource.Profile(renamed.id, renamed.name, renamed.updated, renamed.accent, renamed.enabledCount, renamed.description)
    }

    override fun load(id: String): ConfigsSource.Profile {
        val loaded = profiles.load(id)
        return ConfigsSource.Profile(loaded.id, loaded.name, loaded.updated, loaded.accent, loaded.enabledCount, loaded.description)
    }

    override fun saveCurrent(): ConfigsSource.Profile? {
        val saved = profiles.saveCurrent() ?: return null
        return ConfigsSource.Profile(saved.id, saved.name, saved.updated, saved.accent, saved.enabledCount, saved.description)
    }

    override fun saveSnapshot(name: String): ConfigsSource.Profile {
        val saved = profiles.saveSnapshot(name)
        return ConfigsSource.Profile(saved.id, saved.name, saved.updated, saved.accent, saved.enabledCount, saved.description)
    }

    override fun duplicate(id: String): ConfigsSource.Profile {
        val copy = profiles.duplicate(id)
        return ConfigsSource.Profile(copy.id, copy.name, copy.updated, copy.accent, copy.enabledCount, copy.description)
    }

    override fun delete(id: String) = profiles.delete(id)

    override fun reset() = profiles.reset()

    override fun export(id: String): String = profiles.export(id)

    override fun importAndLoad(code: String): ConfigsSource.Profile {
        val imported = profiles.importAndLoad(code)
        return ConfigsSource.Profile(imported.id, imported.name, imported.updated, imported.accent, imported.enabledCount, imported.description)
    }
}
