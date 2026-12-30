package dev.cinder.fabric

import com.google.gson.JsonObject
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper
import net.minecraft.client.option.KeyBinding
import net.minecraft.client.util.InputUtil
import org.slf4j.LoggerFactory
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.util.UUID

internal class CinderProfiles(
    private val core: CinderCore,
    private val liveConfig: Path,
    private val keys: Map<String, KeyBinding>
) {
    data class Profile(val id: String, val name: String, val updated: Long, val accent: Int, val enabledCount: Int, val description: String = "")
    class ImportPreview internal constructor(
        val name: String, val schema: String, val recognized: Int, val enabled: Int, val accent: Int,
        val unsupported: List<String>, val warnings: List<String>, internal val snapshot: JsonObject
    )

    private fun metadata(id: String, label: String, updated: Long, snapshot: JsonObject, description: String = "") =
        Profile(id, label, updated, accent(snapshot), enabledCount(snapshot), description)

    private fun accent(snapshot: JsonObject) = snapshot.getAsJsonObject("layout")
        ?.get("themeColor")?.asInt ?: dev.cinder.fabric.ui.CinderTheme.DEFAULT_RGB

    private fun enabledCount(snapshot: JsonObject) = snapshot.getAsJsonObject("modules").entrySet()
        .count { it.key in core.modules && it.value.asJsonObject.get("enabled")?.asBoolean == true }

    private data class Saved(val profile: Profile, val snapshot: JsonObject, val text: String,
        val recovery: List<String> = emptyList())

    private val logger = LoggerFactory.getLogger("Cinder")
    private val directory = liveConfig.toAbsolutePath().parent.resolve("cinder-profiles")
    private val activeFile = directory.resolve("active.txt")
    private val journal = directory.resolve("pending-transaction.json")
    private val journalLimit = 6 * CinderConfigFiles.MAX_BYTES
    private var recoveryBlocked = false

    // A redo record is the durable commit intent. Exact backup bytes are captured before any writes,
    // so replay cannot turn a newly written profile into its own backup.
    private fun transactionTarget(key: String): Path = when (key) {
        "active" -> activeFile
        "live" -> liveConfig
        "liveBackup" -> CinderConfigFiles.backup(liveConfig)
        "beforeSwitch" -> directory.resolve("before-switch.json")
        else -> {
            val id = key.substringAfter(':', "")
            val file = path(id)
            when (key.substringBefore(':')) {
                "profile" -> file
                "backup" -> CinderConfigFiles.backup(file)
                else -> throw IllegalArgumentException("Invalid profile transaction target")
            }
        }
    }

    private fun validateTransaction(writes: Map<String, String>) {
        require(writes.isNotEmpty() && writes.size <= 6) { "Invalid profile transaction size" }
        for ((key, value) in writes) {
            transactionTarget(key) // only fixed local paths or validated UUIDs
            require(value.toByteArray(Charsets.UTF_8).size <= CinderConfigFiles.MAX_BYTES)
            if (key == "active") {
                require(value.isEmpty() || UUID.fromString(value).toString() == value) { "Invalid transaction selection" }
            } else {
                if (key.startsWith("profile:") || key.startsWith("backup:")) {
                    // Use the normal envelope, timestamp, schema, layout, setting and keybind validator.
                    // Historical backups may contain settings which the ordinary loader can recover.
                    unpack(key.substringAfter(':'), value)
                } else {
                    val parsed = CinderConfigFiles.parse(value)
                    if (key == "live") validate(parsed)
                    else validate(parsed, legacyLive = true, recover = { /* preserve recoverable historical data */ })
                }
            }
        }
        val id = writes["active"]
        if (!id.isNullOrEmpty()) {
            val selected = path(id)
            require(!Files.exists(deletedFile(selected), NOFOLLOW_LINKS)) { "Transaction selects a deleted profile" }
            // Do not use read(): its backup recovery can write files before the journal is validated.
            val payload = writes["profile:$id"] ?: CinderConfigFiles.read(selected)
            unpack(id, payload)
        }
    }

    private fun replay(writes: Map<String, String>) {
        validateTransaction(writes)
        // Apply in fixed order; marker is last. The journal stays until every replacement succeeds.
        fun order(key: String): Int = when {
            key == "active" -> 4
            key == "live" -> 3
            key.startsWith("profile:") -> 2
            else -> 1
        }
        for ((key, value) in writes.entries.sortedBy { order(it.key) })
            CinderConfigFiles.write(transactionTarget(key), value)
        Files.deleteIfExists(journal)
    }

    private fun recoverTransaction() {
        if (Files.notExists(journal, NOFOLLOW_LINKS)) return
        val record = CinderConfigFiles.parse(CinderConfigFiles.read(journal, journalLimit))
        require(record.get("version")?.asInt == 1) { "Unknown transaction version" }
        val entries = record.requiredObject("writes", "transaction writes")
        val writes = linkedMapOf<String, String>()
        for ((key, value) in entries.entrySet()) {
            require(value.isString()) { "Invalid transaction payload" }
            writes[key] = value.asString
        }
        replay(writes)
        note("Recovered an interrupted Cinder profile transaction")
    }

    private fun ensureTransactionAvailable() {
        check(!recoveryBlocked && Files.notExists(journal, NOFOLLOW_LINKS)) {
            "An interrupted profile transaction is protected; restart to recover it"
        }
    }

    private fun commitWrites(writes: Map<String, String>) {
        ensureTransactionAvailable()
        validateTransaction(writes)
        val record = JsonObject().apply {
            addProperty("version", 1)
            add("writes", JsonObject().apply { for ((key, value) in writes) addProperty(key, value) })
        }
        try {
            CinderConfigFiles.write(journal, record.toString(), journalLimit)
            replay(writes)
        } catch (failure: Exception) {
            if (Files.exists(journal, NOFOLLOW_LINKS)) {
                recoveryBlocked = true
                writable = false
                note("Profile transaction interrupted; restart to finish recovery", failure)
            }
            throw failure
        }
    }

    private fun commitState(selected: String?, snapshot: JsonObject, saved: Saved? = null,
                            previous: Saved? = null, before: JsonObject? = null) {
        val writes = linkedMapOf<String, String>()
        if (previous != null && saved != null) writes["backup:${saved.profile.id}"] = previous.text
        if (saved != null) writes["profile:${saved.profile.id}"] = saved.text
        if (before != null) {
            writes["beforeSwitch"] = before.toString()
            if (writable) writes["liveBackup"] = before.toString()
        } else if (activeId == null) lastSaved?.let { writes["liveBackup"] = it.toString() }
        writes["live"] = snapshot.toString()
        writes["active"] = selected.orEmpty()
        commitWrites(writes)
        if (saved != null) records[saved.profile.id] = saved.profile
        activeId = selected
        lastSaved = snapshot
        writable = true
    }
    private val records = mutableMapOf<String, Profile>()
    private var indexed = false
    private var lastSaved: JsonObject? = null
    private var writable = true
    var warning: String? = null
        private set
    var activeId: String? = null
        private set

    private fun path(id: String): Path {
        require(UUID.fromString(id).toString() == id) { "Invalid profile ID" }
        return directory.resolve("$id.json")
    }

    private fun deletedFile(file: Path) = file.resolveSibling("${file.fileName}.deleted")

    private fun name(value: String): String {
        val text = value.trim()
        require(text.length in 1..48 && Charsets.UTF_8.newEncoder().canEncode(text) && text.none { it.isISOControl() || it == '/' || it == '\\' || it == '§' }) {
            "Use 1–48 characters without slashes or formatting codes"
        }
        return text
    }

    private fun note(message: String, failure: Exception? = null) {
        warning = message
        if (failure != null) logger.warn(message, failure) else logger.warn(message)
    }

    private fun unpack(id: String, text: String): Saved {
        val value = CinderConfigFiles.parse(text)
        val label = value.get("name")
        require(label.isString()) { "Profile is missing its name" }
        val updated = value.get("updated")
        require(updated?.isJsonPrimitive == true && updated.asJsonPrimitive.isNumber) { "Invalid profile timestamp" }
        val recovery = mutableListOf<String>()
        val snapshot = validate(value.requiredObject("snapshot", "profile settings"), recover = { recovery.add(it) })
        return Saved(metadata(id, name(label.asString), updated.asBigDecimal.longValueExact(), snapshot,
            value.get("description")?.takeIf { it.isString() }?.asString?.take(160).orEmpty()), snapshot, text, recovery)
    }

    private fun read(id: String): Saved {
        val file = path(id)
        check(!Files.isRegularFile(deletedFile(file), NOFOLLOW_LINKS)) { "Profile was deleted" }
        try {
            return unpack(id, CinderConfigFiles.read(file))
        } catch (failure: Exception) {
            val backup = CinderConfigFiles.backup(file)
            if (Files.exists(backup, NOFOLLOW_LINKS)) {
                try {
                    val restored = unpack(id, CinderConfigFiles.read(backup))
                    ensureTransactionAvailable()
                    CinderConfigFiles.write(file, restored.text)
                    note("Recovered ${restored.profile.name} from its backup", failure)
                    return restored
                } catch (recovery: Exception) {
                    failure.addSuppressed(recovery)
                }
            }
            throw IllegalStateException("Profile is missing or damaged", failure)
        }
    }

    private fun index() {
        if (indexed) return
        if (!Files.notExists(directory)) Files.list(directory).use { files ->
            files.iterator().forEachRemaining { file ->
                val filename = file.fileName.toString()
                val id = when {
                    filename.endsWith(".json.bak") -> filename.removeSuffix(".json.bak")
                    filename.endsWith(".json") -> filename.removeSuffix(".json")
                    else -> return@forEachRemaining
                }
                val profileFile = runCatching { path(id) }.getOrNull() ?: return@forEachRemaining
                if (records.containsKey(id) || Files.isRegularFile(deletedFile(profileFile), NOFOLLOW_LINKS)) return@forEachRemaining
                try {
                    records[id] = read(id).profile
                } catch (failure: Exception) {
                    note("A damaged profile was skipped. Its files were kept", failure)
                }
            }
        }
        indexed = true
    }

    fun list(): List<Profile> {
        index()
        return records.values.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    private fun unique(label: String, except: String? = null): Boolean {
        index()
        return records.values.none { it.id != except && it.name.equals(label, ignoreCase = true) }
    }

    private fun availableName(base: String, duplicate: Boolean): String {
        val root = name(base)
        if (!duplicate && unique(root)) return root
        var suffix = if (duplicate) 1 else 2
        while (true) {
            val tail = if (duplicate && suffix == 1) " copy" else if (duplicate) " copy $suffix" else " ($suffix)"
            val candidate = root.take(48 - tail.length).dropLastWhile { it.isHighSurrogate() }.trimEnd() + tail
            if (unique(candidate)) return candidate
            suffix++
        }
    }

    fun capture(): JsonObject {
        val source = core.snapshot().apply { addProperty("profileSchema", 1) }
        return core.profileSnapshot(source).apply {
            add("cinderKeybinds", JsonObject().apply {
                source.get("cinderKeybinds")?.takeIf { it.isJsonObject }?.asJsonObject?.entrySet()?.forEach { (id,value) ->
                    if (id !in keys && id !in setOf("bridge_assist", "forge_clicker")) add(id,value.deepCopy())
                }
                for ((id, key) in keys) addProperty(id, KeyBindingHelper.getBoundKeyOf(key).translationKey)
            })
        }
    }

    private fun validate(source: JsonObject, legacyLive: Boolean = false, recover: ((String) -> Unit)? = null): JsonObject {
        val result = core.profileSnapshot(source, legacyLive, recover)
        val saved = if (legacyLive && !source.has("cinderKeybinds")) null
            else source.requiredObject("cinderKeybinds", "Cinder keybinds")
        val bindings = JsonObject()
        saved?.entrySet()?.forEach { (id,value) ->
            if (id !in keys && id !in setOf("bridge_assist", "forge_clicker")) bindings.add(id,value.deepCopy())
        }
        val sourceModules = source.getAsJsonObject("modules")
        val moveTapBinding = sourceModules.selectedLegacyWTap()
        val moveActivityBinding = sourceModules.usesLegacyActivityChunks()
        for ((id, key) in keys) {
            val encoded = when {
                moveActivityBinding && id == "activity_chunks" -> saved?.get("sus_chunks")
                moveActivityBinding && id == "sus_chunks" -> com.google.gson.JsonPrimitive(key.defaultKey.translationKey)
                moveTapBinding && id == "stap" -> com.google.gson.JsonPrimitive(key.defaultKey.translationKey)
                moveTapBinding && id == "wtap" -> saved?.get("stap")
                else -> saved?.get(id)
            }
            if (encoded == null) {
                val newModule = (id.isSprintTap() || id in CinderCore.compatibleMissingModules) && !sourceModules.has(id)
                require(legacyLive || newModule || !source.has("profileSchema") && !source.getAsJsonObject("modules").has(id)) { "Missing keybind $id" }
                require(legacyLive || id !in setOf("__open_gui", "__freelook")) { "Missing keybind $id" }
                bindings.addProperty(id, (if (legacyLive) KeyBindingHelper.getBoundKeyOf(key) else key.defaultKey).translationKey)
                continue
            }
            require(encoded.isString() && encoded.asString.length <= 64) { "Invalid keybind $id" }
            val parsed = runCatching { InputUtil.fromTranslationKey(encoded.asString) }.getOrNull()
            require(parsed != null && parsed.translationKey == encoded.asString) {
                "Invalid keybind $id"
            }
            require(parsed.category != InputUtil.Type.SCANCODE || parsed.code in 0..1024) { "Invalid scan code $id" }
            require(parsed.category != InputUtil.Type.MOUSE || parsed.code in 0..7) { "Invalid mouse keybind $id" }
            require(parsed.category != InputUtil.Type.KEYSYM || parsed.code == -1 || parsed.code in 32..348) {
                "Invalid keyboard keybind $id"
            }
            bindings.add(id, encoded)
        }
        // A reset keybinding must not persist: OneConfig and similar mods can clear foreign bindings and the
        // cleared value used to be captured by autosave. Core keys fall back to their registration defaults.
        for (coreId in listOf("__open_gui", "__freelook")) {
            val coreKey = keys[coreId] ?: continue
            val entry = bindings.get(coreId)
            if (entry == null || entry.asString == InputUtil.UNKNOWN_KEY.translationKey)
                bindings.addProperty(coreId, coreKey.defaultKey.translationKey)
        }
        result.add("cinderKeybinds", bindings)
        return result
    }

    private fun apply(snapshot: JsonObject) {
        core.applySnapshot(snapshot.deepCopy())
        dev.cinder.fabric.ui.CinderTheme.commit(core.layout.number("themeColor",
            dev.cinder.fabric.ui.CinderTheme.DEFAULT_RGB.toDouble()).toInt())
        val bindings = snapshot.getAsJsonObject("cinderKeybinds")
        var changed = false
        for ((id, key) in keys) {
            val next = InputUtil.fromTranslationKey(bindings.get(id).asString)
            if (next != KeyBindingHelper.getBoundKeyOf(key)) {
                while (key.wasPressed()) { /* discard presses queued for the previous binding */ }
                key.isPressed = false
                key.setBoundKey(next)
                changed = true
            }
        }
        if (changed) KeyBinding.updateKeysByCode()
    }

    fun start() {
        try { recoverTransaction() }
        catch (failure: Exception) {
            recoveryBlocked = true
            writable = false
            note("Profile recovery failed; transaction and existing files were retained", failure)
            return
        }
        try {
            if (Files.exists(activeFile, NOFOLLOW_LINKS)) {
                val id = CinderConfigFiles.read(activeFile, 64).trim()
                if (id.isNotEmpty()) {
                    val saved = read(id)
                    apply(saved.snapshot)
                    activeId = id
                    val applied = capture()
                    repairLiveMirror(applied, saved.takeIf { it.recovery.isEmpty() && needsUpgrade(it.snapshot) })
                    warnAboutRecovery(saved)
                    return
                }
            }
        } catch (failure: Exception) {
            note("The active profile could not be loaded. Trying the local setup", failure)
        }
        for (file in listOf(liveConfig, CinderConfigFiles.backup(liveConfig))) {
            if (Files.notExists(file, NOFOLLOW_LINKS)) continue
            try {
                val recovery = mutableListOf<String>()
                val original = CinderConfigFiles.read(file)
                val parsed = CinderConfigFiles.parse(original)
                val snapshot = validate(parsed,
                    legacyLive = true, recover = { recovery.add(it) })
                apply(snapshot)
                val current = capture()
                if (file != liveConfig) {
                    CinderConfigFiles.write(liveConfig, current.toString())
                    note("Recovered the local Cinder setup from its backup")
                } else if (recovery.isEmpty() && (needsUpgrade(snapshot) || keybindsChanged(parsed, current))) {
                    try {
                        commitWrites(linkedMapOf("liveBackup" to original, "live" to current.toString()))
                    } catch (failure: Exception) {
                        note("Could not persist the upgraded local setup", failure)
                    }
                }
                lastSaved = current
                if (recovery.isNotEmpty()) noteRecovery("Local Cinder setup", recovery)
                else if (file == liveConfig) warnAboutMissingSettings(snapshot)
                return
            } catch (failure: Exception) {
                note("The local Cinder setup could not be read. Its files were kept", failure)
            }
        }
        writable = Files.notExists(liveConfig, NOFOLLOW_LINKS)
    }

    /** True when validation repaired stored keybinds, for example a binding another mod had cleared. */
    private fun keybindsChanged(before: JsonObject, after: JsonObject): Boolean {
        val saved = before.getAsJsonObject("cinderKeybinds") ?: return false
        val now = after.getAsJsonObject("cinderKeybinds") ?: return false
        return saved.entrySet().any { (id, value) -> now.get(id)?.asString != value.asString }
    }

    private fun needsUpgrade(snapshot: JsonObject): Boolean {        val states = snapshot.getAsJsonObject("modules")
        return core.missingLegacySettings(snapshot) ||
            CinderCore.compatibleMissingModules.any { it in core.modules && !states.has(it) } ||
            states.getAsJsonObject("activity_chunks")?.getAsJsonObject("settings")?.size() == 0
    }

    private fun warnAboutMissingSettings(snapshot: JsonObject) {
        val restored = core.missingLegacyModules(snapshot)
        if (restored.isNotEmpty())
            note("Missing settings in this older config were restored to defaults: " + restored.joinToString(", "))
    }

    private fun noteRecovery(label: String, recovery: List<String>) {
        note("$label: recovered ${recovery.size} missing or invalid settings. See the log for details")
        logger.warn("Profile recovery details: {}", recovery.joinToString(", "))
    }

    private fun warnAboutRecovery(saved: Saved) {
        if (saved.recovery.isNotEmpty()) noteRecovery(saved.profile.name, saved.recovery)
        else warnAboutMissingSettings(saved.snapshot)
    }

    private fun entry(id: String, label: String, snapshot: JsonObject, description: String = records[id]?.description.orEmpty(),
                      original: Saved? = null): Saved {
        val updated = System.currentTimeMillis()
        val text = (original?.let { CinderConfigFiles.parse(it.text) } ?: JsonObject()).apply {
            addProperty("name", label)
            addProperty("updated", updated)
            if (description.isNotBlank()) addProperty("description", description) else remove("description")
            add("snapshot", snapshot)
        }.toString()
        return Saved(metadata(id, label, updated, snapshot, description), snapshot, text)
    }

    private fun write(saved: Saved, previous: Saved? = null) {
        val writes = linkedMapOf<String,String>()
        if (previous != null) writes["backup:${saved.profile.id}"] = previous.text
        writes["profile:${saved.profile.id}"] = saved.text
        commitWrites(writes)
        records[saved.profile.id] = saved.profile
    }

    private fun mirrorCommitted(snapshot: JsonObject) {
        try {
            commitState(activeId, snapshot)
        } catch (failure: Exception) {
            lastSaved = null
            note("Profile committed, but the local mirror could not be updated", failure)
        }
    }

    private fun upgraded(saved: Saved, snapshot: JsonObject) =
        entry(saved.profile.id, saved.profile.name, snapshot, saved.profile.description, saved)

    // A Float and the decimal parsed from its JSON text can differ as doubles.
    private fun sameSnapshot(left: JsonObject?, right: JsonObject): Boolean =
        left != null && (left == right || left.toString() == right.toString() ||
            CinderConfigFiles.parse(left.toString()) == CinderConfigFiles.parse(right.toString()))

    private fun repairLiveMirror(snapshot: JsonObject, upgrading: Saved? = null) {
        ensureTransactionAvailable()
        try {
            if (Files.exists(liveConfig, NOFOLLOW_LINKS)) {
                require(Files.isRegularFile(liveConfig, NOFOLLOW_LINKS)) { "Local setup is not a regular file" }
                val existing = runCatching { CinderConfigFiles.parse(CinderConfigFiles.read(liveConfig)) }.getOrNull()
                val matches = sameSnapshot(existing, snapshot)
                if (matches && upgrading == null) { lastSaved = snapshot; return }
                // Preserve a differing or damaged mirror without replacing existing backups.
                if (!matches) {
                    Files.createDirectories(directory)
                    val preserved = Files.createTempFile(directory, "before-mirror-repair-", ".backup")
                    Files.copy(liveConfig, preserved, NOFOLLOW_LINKS, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
                }
            }
            if (upgrading != null) commitState(activeId, snapshot, upgraded(upgrading, snapshot), upgrading)
            else mirrorCommitted(snapshot)
        } catch (failure: Exception) {
            lastSaved = null
            note("Active profile loaded; local mirror recovery needs attention", failure)
        }
    }

    private fun select(id: String?) {
        if (activeId != id) commitState(id, capture())
    }

    private fun newEntry(label: String, snapshot: JsonObject, original: Saved? = null): Saved {
        index()
        require(records.size < 200) { "The profile limit is 200" }
        require(unique(label)) { "A profile already has that name" }
        return entry(UUID.randomUUID().toString(), label, validate(snapshot, recover = original?.let { { _: String -> } }), original?.profile?.description.orEmpty(), original)
    }

    fun create(displayName: String): Profile {
        ensureTransactionAvailable()
        check(writable) { "Load or import a profile to recover the damaged local setup first" }
        autoSave()
        val saved = newEntry(name(displayName), capture())
        commitState(saved.profile.id, saved.snapshot, saved)
        return saved.profile
    }

    fun save(id: String): Profile {
        ensureTransactionAvailable()
        check(writable) { "Load or import a profile to recover the damaged local setup first" }
        val original = read(id)
        val snapshot = capture()
        val saved = entry(id, original.profile.name, snapshot, original.profile.description, original)
        val changed = original.recovery.isNotEmpty() || !sameSnapshot(original.snapshot, snapshot)
        if (changed) commitState(id, snapshot, saved, original)
        else commitState(id, snapshot)
        return records[id] ?: original.profile
    }

    fun saveCurrent(): Profile? {
        activeId?.let { return save(it) }
        ensureTransactionAvailable()
        check(writable) { "Create or import a profile to recover the damaged local setup first" }
        commitState(null, capture())
        return null
    }

    fun saveSnapshot(displayName: String): Profile {
        ensureTransactionAvailable()
        check(writable) { "Create or import a profile to recover the damaged local setup first" }
        autoSave()
        val label = name(displayName)
        val existing = records.values.firstOrNull { it.name.equals(label, ignoreCase = true) }
        val snapshot = capture()
        val original = existing?.let { read(it.id) }
        val saved = if (original != null) {
            entry(original.profile.id, original.profile.name, snapshot, original.profile.description, original)
        } else {
            newEntry(label, snapshot)
        }
        val current = capture()
        commitState(activeId, current, saved, original)
        return records[saved.profile.id] ?: saved.profile
    }

    fun autoSave() {
        if (!writable || recoveryBlocked) return
        val snapshot = capture()
        if (snapshot == lastSaved) return
        val id = activeId
        if (id != null) {
            val original = read(id)
            if (!sameSnapshot(original.snapshot, snapshot))
                commitState(id, snapshot, entry(id, original.profile.name, snapshot, original.profile.description, original), original)
            else commitState(id, snapshot)
        } else commitState(null, snapshot)
    }

    fun rename(id: String, value: String): Profile {
        ensureTransactionAvailable()
        val label = name(value)
        require(unique(label, id)) { "A profile already has that name" }
        val original = read(id)
        return entry(id, label, original.snapshot, original.profile.description, original).also { write(it, original) }.profile
    }

    fun duplicate(id: String): Profile {
        ensureTransactionAvailable()
        val original = read(id)
        val copy = newEntry(availableName(original.profile.name, duplicate = true), original.snapshot, original)
        write(copy)
        return copy.profile
    }

    fun delete(id: String) {
        ensureTransactionAvailable()
        val original = read(id)
        val file = path(id)
        val deleted = deletedFile(file)
        val wasActive = activeId == id
        PortableFileMoves.moveWithoutReplacement(file, deleted)
        records.remove(id)
        // Clear the active marker only after the move succeeded: select(null) writes the live
        // setup (including unsaved changes) and the empty marker without reading the profile,
        // so the store can never end up pointing at a tombstoned profile. A failed move above
        // leaves the marker untouched.
        if (wasActive) {
            try {
                select(null)
            } catch (failure: Exception) {
                // Roll the tombstone back so the store returns to the exact pre-call state
                // instead of stranding the active marker on a deleted profile. Startup recovery
                // would also skip a stranded tombstone, but the live state must stay consistent.
                runCatching { PortableFileMoves.moveWithoutReplacement(deleted, file) }
                    .onSuccess { records[id] = original.profile }
                    .onFailure { rollbackFailure -> failure.addSuppressed(rollbackFailure) }
                throw failure
            }
        }
        // Keep the tombstone until the backup is gone so a restart cannot resurrect the profile.
        runCatching {
            Files.deleteIfExists(CinderConfigFiles.backup(file))
            Files.deleteIfExists(deleted)
        }.onFailure { logger.warn("Could not finish removing the deleted Cinder profile", it) }
    }

    private fun rollback(failure: Exception, action: () -> Unit) {
        try {
            action()
        } catch (recovery: Exception) {
            failure.addSuppressed(recovery)
            note("Cinder could not finish recovery. A backup is available", failure)
        }
    }

    private fun replace(snapshot: JsonObject, selected: String?, makeSaved: ((JsonObject) -> Saved)? = null,
                        original: Saved? = null) {
        ensureTransactionAvailable()
        val previous = capture()
        if (!writable && Files.isRegularFile(liveConfig, NOFOLLOW_LINKS)) {
            Files.createDirectories(directory)
            val preserved = Files.createTempFile(directory, "damaged-setup-", ".backup")
            Files.copy(liveConfig, preserved, NOFOLLOW_LINKS, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        }
        try {
            apply(snapshot)
            val applied = capture()
            val saved = makeSaved?.invoke(applied)
            commitState(selected, applied, saved, original, previous)
        } catch (failure: Exception) {
            rollback(failure) { apply(previous) }
            throw failure
        }
    }

    /** A placeholder occupying the state directory must fail before any config state is touched. */
    private fun requireStateDirectory() {
        val marker = directory.resolve("active.txt")
        if (Files.exists(marker, NOFOLLOW_LINKS) && !Files.isRegularFile(marker, NOFOLLOW_LINKS))
            throw java.io.IOException("Profile marker is not a regular file")
    }

    fun load(id: String): Profile {
        ensureTransactionAvailable()
        requireStateDirectory()
        // A placeholder path (for example a directory) must fail before any state is touched.
        if (writable) autoSave()
        val saved = read(id)
        if (saved.recovery.isEmpty() && needsUpgrade(saved.snapshot))
            replace(saved.snapshot, id, { applied -> upgraded(saved, applied) }, saved)
        else replace(saved.snapshot, id)
        warnAboutRecovery(saved)
        return saved.profile
    }

    fun reset() {
        ensureTransactionAvailable()
        val defaults = core.defaultsSnapshot().apply {
            addProperty("profileSchema", 1)
            add("cinderKeybinds", JsonObject().apply {
                for ((id, key) in keys) addProperty(id, key.defaultKey.translationKey)
            })
        }
        val original = activeId?.let { read(it) }
        replace(validate(defaults), activeId, original?.let { old ->
            { applied -> entry(old.profile.id, old.profile.name, applied, old.profile.description, old) }
        }, original)
    }

    fun export(id: String): String {
        if (activeId == id) autoSave()
        val saved = read(id)
        return CinderConfigCode.encode(saved.profile.name, saved.snapshot)
    }

    fun importAndLoad(code: String): Profile = applyImport(previewCode(code))

    fun importFile(file: Path): Profile = applyImport(previewFile(file))

    fun previewCode(code: String): ImportPreview {
        val (label, snapshot) = CinderConfigCode.decode(code)
        return preview(label, snapshot)
    }

    fun previewFile(file: Path): ImportPreview {
        require(file.fileName.toString().endsWith(".json", ignoreCase = true)) { "Choose a Cinder .json file" }
        val source = try {
            CinderConfigFiles.parse(CinderConfigFiles.read(file))
        } catch (failure: com.google.gson.JsonParseException) {
            throw IllegalArgumentException("Invalid JSON in the selected config file", failure)
        }
        val (label, snapshot) = if (source.has("snapshot")) {
            val label = source.get("name")
            require(label.isString()) { "Profile is missing its name" }
            label.asString to source.requiredObject("snapshot", "profile settings")
        } else {
            val fallback = file.fileName.toString().dropLast(5).take(48)
            fallback to source
        }
        return preview(label, snapshot, legacyLive = !source.has("snapshot") && !snapshot.has("profileSchema"))
    }

    private fun preview(label: String, source: JsonObject, legacyLive: Boolean = false): ImportPreview {
        val snapshot = validate(source, legacyLive)
        val modules = source.getAsJsonObject("modules")
        val normalized = snapshot.getAsJsonObject("modules")
        val recognized = modules.keySet().count { it in core.modules }
        val unsupported = buildList {
            for ((id, module) in modules.entrySet()) {
                val known = core.modules[id]
                if (known == null) add(id)
                else {
                    val fields = known.keys.toSet()
                    module.asJsonObject.getAsJsonObject("settings")?.keySet()
                        ?.filterNot(fields::contains)?.forEach { add("$id.$it") }
                }
            }
        }
        val warnings = buildList {
            if (!source.has("profileSchema")) add("Legacy configuration")
            if (core.missingLegacySettings(snapshot)) add("Missing settings use Cinder defaults")
            if (unsupported.isNotEmpty()) add("Unsupported entries are inert, omitted or migrated; no unknown module is executed")
            if (source.has("friends")) add("This profile includes a friends list")
        }
        val enabled = modules.keySet().count { it in core.modules &&
            normalized.getAsJsonObject(it)?.get("enabled")?.asBoolean == true }
        val schema = source.get("profileSchema")?.asString?.let { "Profile $it / settings " + (source.get("schema")?.asString ?: "1") } ?: "Legacy"
        return ImportPreview(name(label), schema, recognized, enabled, accent(snapshot), unsupported, warnings, snapshot)
    }

    fun applyImport(preview: ImportPreview): Profile = importSnapshot(preview.name, preview.snapshot)

    private fun importSnapshot(label: String, snapshot: JsonObject): Profile {
        ensureTransactionAvailable()
        requireStateDirectory()
        val saved = newEntry(availableName(label, duplicate = false), snapshot)
        autoSave()
        replace(saved.snapshot, saved.profile.id, { applied ->
            entry(saved.profile.id, saved.profile.name, applied, saved.profile.description)
        })
        val restored = core.missingLegacyModules(saved.snapshot).map { "Missing fields in an older config for $it" }
        if (restored.isNotEmpty()) noteRecovery(saved.profile.name, restored) else warnAboutMissingSettings(saved.snapshot)
        return records[saved.profile.id] ?: saved.profile
    }
}
