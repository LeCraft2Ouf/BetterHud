package kr.toxicity.hud.manager

import kr.toxicity.hud.api.manager.ConfigManager
import kr.toxicity.hud.api.manager.ConfigManager.DebugLevel
import kr.toxicity.hud.api.plugin.ReloadInfo
import kr.toxicity.hud.api.version.MinecraftVersion
import kr.toxicity.hud.configuration.PluginConfiguration
import kr.toxicity.hud.pack.PackGenerator
import kr.toxicity.hud.pack.PackType
import kr.toxicity.hud.resource.GlobalResource
import kr.toxicity.hud.resource.KeyResource
import kr.toxicity.hud.util.*
import java.io.File
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object ConfigManagerImpl : BetterHudManager, ConfigManager {

    override val managerName: String = "Config"
    override val supportExternalPacks: Boolean = false

    var key = KeyResource(NAME_SPACE)
        private set
    private var line = 1

    var autoSaveTime = 300L * 20
        private set
    var locationProvideTime = 20L * 20
        private set

    var bossbarResourcePackLine = line
        private set

    var defaultHud = emptyList<String>()
        private set
    var defaultPopup = emptyList<String>()
        private set
    var defaultCompass = emptyList<String>()
        private set
    var versionCheck = true
        private set

    var numberFormat = DecimalFormat("#,###.#", DecimalFormatSymbols.getInstance(Locale.ROOT))
        private set

    /**
     * Locale appliquée aux [DecimalFormat] créés à partir de `number-format` et des motifs YAML
     * (séparateurs milliers / décimaux : ex. [Locale.FRANCE] → espace fine + virgule).
     */
    var numberFormatLocale: Locale = Locale.ROOT
        private set
    var defaultFontName = "font.ttf"
        private set
    var tickSpeed = 1L
        private set
    var disableToBedrockPlayer = true
        private set
    var buildFolderLocation = "BetterHud/build".replace('/', File.separatorChar)
        private set
    var enableProtection = true
        private set
    var forceUpdate = false
        private set

    var mergeBossBar = true
        private set
    var packType = PackType.ZIP
        private set
    var enableSelfHost = false
        private set
    var selfHostIp = "*"
        private set
    var selfHostPort = 8163
        private set
    var mergeOtherFolders = emptyList<String>()
        private set

    var loadingHead = "random"
        private set
    private var debug = false
    private var debugLevel = DebugLevel.ASSETS

    var resourcePackObfuscation = false
        private set

    var clearBuildFolder = true
        private set

    var minecraftJarVersion: MinecraftVersion? = null

    var loadMinecraftDefaultTextures = true
        private set
    var includedMinecraftTextures = listOf(
        "block",
        "item"
    )
        private set

    var useLegacyFormat = false
    var legacySerializer = LEGACY_AMPERSAND
        private set
    private var removeDefaultHotbar = false
    var disableLegacyOffset = false
        private set

    val namespace
        get() = key.namespace

    var mergeWithExternalResources = false
        private set

    override fun start() {
        preReload()
    }

    override fun reload(workingDirectory: File, info: ReloadInfo, resource: GlobalResource) {
        if (removeDefaultHotbar) {
            PLUGIN.loadAssets("empty") { n, i ->
                val read = i.readAllBytes()
                PackGenerator.addTask(n.split('/')) {
                    read
                }
            }
        }
    }

    override fun preReload() {
        runCatching {
            File(DATA_FOLDER, "version.txt").bufferedWriter().use {
                it.write(BOOTSTRAP.version())
            }
            val yaml = PluginConfiguration.CONFIG.create()
            debug = yaml.getAsBoolean("debug", false)
            autoSaveTime = yaml.getAsLong("auto-save-time", 300) * 20
            locationProvideTime = yaml.getAsLong("location-provide-time", 1) * 20
            debugLevel = runCatching {
                DebugLevel.valueOf(yaml.getAsString("debug-level", "asset").uppercase())
            }.getOrElse {
                DebugLevel.ASSETS
            }
            defaultHud = yaml["default-hud"]?.asArray()?.map {
                it.asString()
            } ?: emptyList()
            defaultPopup = yaml["default-popup"]?.asArray()?.map {
                it.asString()
            } ?: emptyList()
            defaultCompass = yaml["default-compass"]?.asArray()?.map {
                it.asString()
            } ?: emptyList()
            yaml["default-font-name"]?.asString()?.let {
                defaultFontName = it
            }
            yaml["pack-type"]?.asString()?.let {
                runCatching {
                    packType = PackType.valueOf(it.uppercase())
                }.handleFailure {
                    "Unable to find this pack type: $it"
                }
            }
            tickSpeed = yaml.getAsLong("tick-speed", 1)
            numberFormatLocale = yaml["number-format-locale"]?.asString()?.let(::parseNumberFormatLocale)
                ?: Locale.ROOT
            numberFormat = yaml["number-format"]?.asString()?.let { pattern ->
                runCatching {
                    createDecimalFormat(pattern)
                }.handleFailure {
                    "Unable to read this number-format: $pattern"
                }.getOrNull()
            } ?: createDecimalFormat("#,###.#")
            disableToBedrockPlayer = yaml.getAsBoolean("disable-to-bedrock-player", true)
            yaml["build-folder-location"]?.asString()?.let {
                buildFolderLocation = it.replace('/', File.separatorChar)
            }
            line = yaml.getAsInt("bossbar-line", 1).coerceAtLeast(1).coerceAtMost(7)
            var newLine = yaml.getAsInt("bossbar-resource-pack-line", 0)
            if (newLine < 1) {
                newLine = line
            }
            if (bossbarResourcePackLine != newLine) {
                bossbarResourcePackLine = newLine
            }
            versionCheck = yaml.getAsBoolean("version-check", false)
            enableProtection = yaml.getAsBoolean("enable-protection", false)
            mergeBossBar = yaml.getAsBoolean("merge-boss-bar", true)
            enableSelfHost = yaml.getAsBoolean("enable-self-host", false)
            mergeOtherFolders = yaml["merge-other-folders"]?.asArray()?.map {
                it.asString()
            } ?: emptyList()
            yaml["self-host-ip"]?.asString()?.let { ip ->
                selfHostIp = ip
            }
            selfHostPort = yaml.getAsInt("self-host-port", 8163)
            forceUpdate = yaml.getAsBoolean("force-update", false)
            resourcePackObfuscation = yaml.getAsBoolean("resourcepack-obfuscation", false)
            if (yaml.getAsBoolean("metrics", false)) {
                BOOTSTRAP.startMetrics()
            } else {
                BOOTSTRAP.endMetrics()
            }
            yaml["loading-head"]?.asString()?.let {
                loadingHead = it
            }
            clearBuildFolder = yaml.getAsBoolean("clear-build-folder", true)
            loadMinecraftDefaultTextures = yaml.getAsBoolean("load-minecraft-default-textures", true)
            includedMinecraftTextures = yaml["included-minecraft-list"]?.asArray()?.map {
                it.asString()
            } ?: emptyList()
            useLegacyFormat = yaml.getAsBoolean("use-legacy-format",  false)
            yaml["legacy-serializer"]?.asString()?.let {
                runCatching {
                    legacySerializer = it.toLegacySerializer()
                }.handleFailure {
                    "Unable to find this legacy serializer: $it"
                }
            }
            key = KeyResource(yaml["namespace"]?.asString() ?: NAME_SPACE)
            minecraftJarVersion = yaml["minecraft-jar-version"]?.asString()?.let {
                runCatching {
                    it.toMinecraftVersion()
                }.getOrNull()
            }
            removeDefaultHotbar = yaml.getAsBoolean("remove-default-hotbar", false)
            disableLegacyOffset = yaml.getAsBoolean("disable-legacy-offset", false)
            mergeWithExternalResources = yaml.getAsBoolean("merge-with-external-resources", true)
        }.handleFailure {
            "Unable to load config.yml"
        }
    }
    override fun end() {
    }

    fun createDecimalFormat(pattern: String): DecimalFormat =
        DecimalFormat(pattern, DecimalFormatSymbols.getInstance(numberFormatLocale))

    private fun parseNumberFormatLocale(raw: String): Locale {
        val s = raw.trim()
        if (s.isEmpty()) return Locale.ROOT
        return when (s.uppercase(Locale.ROOT)) {
            "DEFAULT" -> Locale.getDefault(Locale.Category.FORMAT)
            "ROOT" -> Locale.ROOT
            "US", "EN_US" -> Locale.US
            "UK", "GB", "EN_GB" -> Locale.UK
            "FR", "FR_FR", "FRANCE", "FRENCH" -> Locale.FRANCE
            "DE", "DE_DE", "GERMAN", "GERMANY" -> Locale.GERMANY
            "IT", "IT_IT", "ITALY", "ITALIAN" -> Locale.ITALY
            else -> runCatching {
                Locale.forLanguageTag(s.replace('_', '-'))
            }.getOrElse {
                warn("Unknown number-format-locale: $raw, using ROOT")
                Locale.ROOT
            }
        }
    }

    override fun getBossbarLine(): Int = line
    override fun getDebugLevel(): DebugLevel = debugLevel
    override fun debug(): Boolean = debug
}