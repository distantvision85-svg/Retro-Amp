package com.retroamp.player.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Declarative BLUEPRINT_V4 High-Craft Hardware Deck Architecture.
 *
 * Replaces flat vertical section stacks with:
 * 1. A 3-pass physical material & directional lighting rig (BlueprintV4LightingRig)
 * 2. A recursive composable layout tree (COLUMN, ROW, SPLIT_STAGE, OVERLAY_HOST + hardware leaves)
 * 3. Named switchable drawer modules (AUDIO_COIL, QUEUE, EQ_MATRIX)
 * 4. Declarative zero-dead-control action & telemetry bindings (BlueprintV4Contract)
 */
data class BlueprintV4LightingRig(
    val material: String = "OBSIDIAN_STEEL",          // OBSIDIAN_STEEL, PORCELAIN_GLOSS, BRUSHED_ALUMINUM, ANODIZED_TITANIUM, BAKED_ENAMEL, WALNUT_BRASS, CYBER_ACRYLIC
    val bezelProfile: String = "CHAMFERED_BULKHEAD",  // CHAMFERED_BULKHEAD, LCARS_ELBOW, ROUNDED_PORCELAIN, RIVETED_INDUSTRIAL, TWIN_RACK, CIRCULAR_PLINTH
    val keyLightDeg: Float = 315f,                    // 0..360 directional specular angle
    val specularStrength: Float = 0.72f,              // 0..1 rim specular highlight intensity
    val recessDepth: Float = 0.80f,                   // 0..1 inner display/control well depth
    val ambientBloom: Float = 0.75f,                  // 0..1 neon/plasma halo bloom multiplier
    val audioReactiveGlow: Boolean = true             // modulates bloom with live bass/RMS energy
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("material", material)
        put("bezelProfile", bezelProfile)
        put("keyLightDeg", keyLightDeg.toDouble())
        put("specularStrength", specularStrength.toDouble())
        put("recessDepth", recessDepth.toDouble())
        put("ambientBloom", ambientBloom.toDouble())
        put("audioReactiveGlow", audioReactiveGlow)
    }

    companion object {
        fun fromJson(obj: JSONObject?): BlueprintV4LightingRig {
            if (obj == null) return BlueprintV4LightingRig()
            return BlueprintV4LightingRig(
                material = obj.optString("material", "OBSIDIAN_STEEL").trim().uppercase().ifBlank { "OBSIDIAN_STEEL" },
                bezelProfile = obj.optString("bezelProfile", "CHAMFERED_BULKHEAD").trim().uppercase().ifBlank { "CHAMFERED_BULKHEAD" },
                keyLightDeg = obj.optDouble("keyLightDeg", 315.0).toFloat().coerceIn(0f, 360f),
                specularStrength = obj.optDouble("specularStrength", 0.72).toFloat().coerceIn(0f, 1f),
                recessDepth = obj.optDouble("recessDepth", 0.80).toFloat().coerceIn(0f, 1f),
                ambientBloom = obj.optDouble("ambientBloom", 0.75).toFloat().coerceIn(0f, 1f),
                audioReactiveGlow = obj.optBoolean("audioReactiveGlow", true)
            )
        }
    }
}

data class BlueprintV4ControlBinding(
    val id: String,
    val label: String,
    val subLabel: String = "",
    val action: String,                               // e.g. PLAY_PAUSE, PREV, NEXT, STOP_STANDBY, SHUFFLE, REPEAT, CYCLE_EQ_PRESET, CYCLE_SPEED, TOGGLE_DRAWER:AUDIO_COIL
    val accentRole: String = "SECONDARY",             // PRIMARY, SECONDARY, HERO, DANGER
    val weight: Float = 1f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("label", label)
        if (subLabel.isNotBlank()) put("subLabel", subLabel)
        put("action", action)
        put("accentRole", accentRole)
        put("weight", weight.toDouble())
    }

    companion object {
        fun fromJson(obj: JSONObject): BlueprintV4ControlBinding = BlueprintV4ControlBinding(
            id = obj.optString("id", "ctrl").trim().lowercase().ifBlank { "ctrl" },
            label = obj.optString("label", "").trim(),
            subLabel = obj.optString("subLabel", "").trim(),
            action = obj.optString("action", "PLAY_PAUSE").trim().uppercase(),
            accentRole = obj.optString("accentRole", "SECONDARY").trim().uppercase().ifBlank { "SECONDARY" },
            weight = obj.optDouble("weight", 1.0).toFloat().coerceIn(0.4f, 4f)
        )
    }
}

data class BlueprintV4LayoutNode(
    val type: String,                                 // Containers: COLUMN, ROW, SPLIT_STAGE, OVERLAY_HOST | Leaves: BULKHEAD_HEADER, VISUALIZER_WELL, TELEMETRY_CLUSTER, NOW_PLAYING_CONSOLE, TRANSPORT_DECK, AUDIO_COIL_MATRIX, QUEUE_DRAWER, ENGINEERING_BEZEL
    val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val weight: Float = 0f,
    val variant: String = "DEFAULT",                  // e.g. WARP_PLASMA, MIRROR_LED_10, RADIAL_RING, CRT_WAVE, SPECTRUM_BARS, PRIMARY_PILLS, SECONDARY_PILLS
    val drawerId: String = "",                        // target drawer ID for OVERLAY_HOST or ENGINEERING_BEZEL
    val telemetryKeys: List<String> = emptyList(),    // CORE_STABILITY, RESONANCE, AUDIO_FLUX, DB_GAIN, BITRATE, WARP_SPEED
    val controls: List<BlueprintV4ControlBinding> = emptyList(),
    val children: List<BlueprintV4LayoutNode> = emptyList()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("type", type)
        if (id.isNotBlank()) put("id", id)
        if (title.isNotBlank()) put("title", title)
        if (subtitle.isNotBlank()) put("subtitle", subtitle)
        if (weight > 0f) put("weight", weight.toDouble())
        if (variant.isNotBlank() && variant != "DEFAULT") put("variant", variant)
        if (drawerId.isNotBlank()) put("drawerId", drawerId)
        if (telemetryKeys.isNotEmpty()) put("telemetryKeys", JSONArray(telemetryKeys))
        if (controls.isNotEmpty()) {
            val arr = JSONArray()
            controls.forEach { arr.put(it.toJson()) }
            put("controls", arr)
        }
        if (children.isNotEmpty()) {
            val arr = JSONArray()
            children.forEach { arr.put(it.toJson()) }
            put("children", arr)
        }
    }

    companion object {
        fun fromJson(obj: JSONObject): BlueprintV4LayoutNode {
            val tKeys = mutableListOf<String>()
            obj.optJSONArray("telemetryKeys")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val k = arr.optString(i).trim().uppercase()
                    if (k.isNotBlank()) tKeys.add(k)
                }
            }
            val ctrls = mutableListOf<BlueprintV4ControlBinding>()
            obj.optJSONArray("controls")?.let { arr ->
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { ctrls.add(BlueprintV4ControlBinding.fromJson(it)) }
                }
            }
            val kids = mutableListOf<BlueprintV4LayoutNode>()
            obj.optJSONArray("children")?.let { arr ->
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { kids.add(fromJson(it)) }
                }
            }
            return BlueprintV4LayoutNode(
                type = obj.optString("type", "COLUMN").trim().uppercase(),
                id = obj.optString("id", "").trim(),
                title = obj.optString("title", "").trim(),
                subtitle = obj.optString("subtitle", "").trim(),
                weight = obj.optDouble("weight", 0.0).toFloat().coerceIn(0f, 6f),
                variant = obj.optString("variant", "DEFAULT").trim().uppercase().ifBlank { "DEFAULT" },
                drawerId = obj.optString("drawerId", "").trim().uppercase(),
                telemetryKeys = tKeys,
                controls = ctrls,
                children = kids
            )
        }
    }
}

data class BlueprintV4Spec(
    val schemaVersion: Int = 4,
    val chassisStyle: String = "DECLARATIVE_V4",      // DECLARATIVE_V4 or flagship native override (WARP_CORE_ENGINEERING, KEROPPI_POND, HELLO_KITTY_STUDIO)
    val lighting: BlueprintV4LightingRig = BlueprintV4LightingRig(),
    val root: BlueprintV4LayoutNode = defaultRoot(),
    val drawers: Map<String, BlueprintV4LayoutNode> = defaultDrawers(),
    val defaultDrawer: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("schemaVersion", schemaVersion)
        put("chassisStyle", chassisStyle)
        put("lighting", lighting.toJson())
        put("root", root.toJson())
        if (drawers.isNotEmpty()) {
            val dObj = JSONObject()
            drawers.forEach { (k, v) -> dObj.put(k, v.toJson()) }
            put("drawers", dObj)
        }
        if (defaultDrawer.isNotBlank()) put("defaultDrawer", defaultDrawer)
    }

    companion object {
        fun defaultDrawers(): Map<String, BlueprintV4LayoutNode> = linkedMapOf(
            "AUDIO_COIL" to BlueprintV4LayoutNode(
                type = "AUDIO_COIL_MATRIX",
                id = "audio_coil_drawer",
                title = "AUDIO COIL // GAIN & FREQUENCY MATRIX"
            ),
            "QUEUE" to BlueprintV4LayoutNode(
                type = "QUEUE_DRAWER",
                id = "queue_drawer",
                title = "SUB-SPACE QUEUE"
            )
        )

        fun defaultRoot(): BlueprintV4LayoutNode = BlueprintV4LayoutNode(
            type = "COLUMN",
            id = "deck_root",
            children = listOf(
                BlueprintV4LayoutNode(
                    type = "BULKHEAD_HEADER",
                    title = "ULTRA-AMP",
                    subtitle = "BLUEPRINT V4 // HARDWARE AUDIO ENGINE",
                    telemetryKeys = listOf("BITRATE")
                ),
                BlueprintV4LayoutNode(
                    type = "OVERLAY_HOST",
                    id = "main_stage_host",
                    weight = 1f,
                    children = listOf(
                        BlueprintV4LayoutNode(
                            type = "SPLIT_STAGE",
                            variant = "WARP_PLASMA",
                            telemetryKeys = listOf("CORE_STABILITY", "RESONANCE", "AUDIO_FLUX", "DB_GAIN")
                        )
                    )
                ),
                BlueprintV4LayoutNode(
                    type = "NOW_PLAYING_CONSOLE",
                    telemetryKeys = listOf("WARP_SPEED")
                ),
                BlueprintV4LayoutNode(
                    type = "TRANSPORT_DECK",
                    variant = "PRIMARY_PILLS",
                    controls = listOf(
                        BlueprintV4ControlBinding("prev", "PREV", "01-PREV", "PREV", "SECONDARY", 0.92f),
                        BlueprintV4ControlBinding("play", "PLAY / PAUSE", "02-PLAY", "PLAY_PAUSE", "HERO", 1.38f),
                        BlueprintV4ControlBinding("next", "NEXT", "03-NEXT", "NEXT", "SECONDARY", 0.92f)
                    )
                ),
                BlueprintV4LayoutNode(
                    type = "TRANSPORT_DECK",
                    variant = "SECONDARY_PILLS",
                    controls = listOf(
                        BlueprintV4ControlBinding("shuffle", "SHUFFLE", "RND", "SHUFFLE", "SECONDARY"),
                        BlueprintV4ControlBinding("repeat", "REPEAT", "LOOP", "REPEAT", "SECONDARY"),
                        BlueprintV4ControlBinding("eq", "EQ PRESET", "EQ", "CYCLE_EQ_PRESET", "SECONDARY"),
                        BlueprintV4ControlBinding("coil", "AUDIO COIL", "MATRIX", "TOGGLE_DRAWER:AUDIO_COIL", "SECONDARY"),
                        BlueprintV4ControlBinding("standby", "STANDBY", "STOP", "STOP_STANDBY", "SECONDARY")
                    )
                ),
                BlueprintV4LayoutNode(
                    type = "ENGINEERING_BEZEL",
                    title = "ENGINEERING SOUND INTERFACE // SUB-SPACE HARMONICS",
                    drawerId = "QUEUE"
                )
            )
        )

        fun fromJson(obj: JSONObject?): BlueprintV4Spec? {
            if (obj == null) return null
            val rootObj = obj.optJSONObject("root")
            val drawerMap = linkedMapOf<String, BlueprintV4LayoutNode>()
            obj.optJSONObject("drawers")?.let { dObj ->
                val keys = dObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next().trim().uppercase()
                    dObj.optJSONObject(key)?.let { drawerMap[key] = BlueprintV4LayoutNode.fromJson(it) }
                }
            }
            return BlueprintV4Spec(
                schemaVersion = obj.optInt("schemaVersion", 4).coerceAtLeast(4),
                chassisStyle = obj.optString("chassisStyle", "DECLARATIVE_V4").trim().uppercase().ifBlank { "DECLARATIVE_V4" },
                lighting = BlueprintV4LightingRig.fromJson(obj.optJSONObject("lighting")),
                root = if (rootObj != null) BlueprintV4LayoutNode.fromJson(rootObj) else defaultRoot(),
                drawers = if (drawerMap.isNotEmpty()) drawerMap else defaultDrawers(),
                defaultDrawer = obj.optString("defaultDrawer", "").trim().uppercase()
            )
        }
    }
}

/**
 * Shift-left runtime & unit-test contract validator for BLUEPRINT_V4 packs.
 * Enforces structural integrity, zero dead controls, valid material/lighting enums,
 * and valid drawer bindings before rendering or shipping.
 */
object BlueprintV4Contract {
    val VALID_MATERIALS = setOf(
        "OBSIDIAN_STEEL", "PORCELAIN_GLOSS", "BRUSHED_ALUMINUM",
        "ANODIZED_TITANIUM", "BAKED_ENAMEL", "WALNUT_BRASS", "CYBER_ACRYLIC"
    )
    val VALID_BEZELS = setOf(
        "CHAMFERED_BULKHEAD", "LCARS_ELBOW", "ROUNDED_PORCELAIN",
        "RIVETED_INDUSTRIAL", "TWIN_RACK", "CIRCULAR_PLINTH"
    )
    val VALID_CONTAINERS = setOf("COLUMN", "ROW", "SPLIT_STAGE", "OVERLAY_HOST")
    val VALID_LEAVES = setOf(
        "BULKHEAD_HEADER", "VISUALIZER_WELL", "TELEMETRY_CLUSTER",
        "NOW_PLAYING_CONSOLE", "TRANSPORT_DECK", "AUDIO_COIL_MATRIX",
        "QUEUE_DRAWER", "ENGINEERING_BEZEL"
    )
    val VALID_NODE_TYPES = VALID_CONTAINERS + VALID_LEAVES
    val VALID_TELEMETRY_KEYS = setOf(
        "CORE_STABILITY", "RESONANCE", "AUDIO_FLUX", "DB_GAIN", "BITRATE", "WARP_SPEED"
    )
    val VALID_BASE_ACTIONS = setOf(
        "PLAY_PAUSE", "PREV", "NEXT", "STOP_STANDBY",
        "SHUFFLE", "REPEAT", "CYCLE_EQ_PRESET", "TOGGLE_EQ",
        "CYCLE_SPEED", "TOGGLE_MUTE", "OPEN_FULLSCREEN_VIS",
        "OPEN_PREFS", "OPEN_SCANNER", "TOGGLE_TOOLS_DOCK",
        "TOGGLE_CHAT", "CLOSE_DRAWER", "CLOSE_APP"
    )

    const val MAX_TREE_DEPTH = 6

    fun isValidAction(action: String, drawerKeys: Set<String>): Boolean {
        val norm = action.trim().uppercase()
        if (norm in VALID_BASE_ACTIONS) return true
        if (norm.startsWith("OPEN_DRAWER:") || norm.startsWith("TOGGLE_DRAWER:")) {
            val target = norm.substringAfter(":").trim()
            return target.isNotEmpty() && target in drawerKeys
        }
        return false
    }

    fun validate(spec: BlueprintV4Spec): List<String> {
        val errors = mutableListOf<String>()
        if (spec.schemaVersion < 4) {
            errors.add("schemaVersion must be >= 4 (got ${spec.schemaVersion})")
        }
        if (spec.lighting.material !in VALID_MATERIALS) {
            errors.add("Unsupported lighting.material: ${spec.lighting.material}")
        }
        if (spec.lighting.bezelProfile !in VALID_BEZELS) {
            errors.add("Unsupported lighting.bezelProfile: ${spec.lighting.bezelProfile}")
        }
        val drawerKeys = spec.drawers.keys
        if (spec.defaultDrawer.isNotBlank() && spec.defaultDrawer !in drawerKeys) {
            errors.add("defaultDrawer '${spec.defaultDrawer}' not found in drawers")
        }

        fun visit(node: BlueprintV4LayoutNode, depth: Int, path: String) {
            if (depth > MAX_TREE_DEPTH) {
                errors.add("Layout tree exceeds max depth $MAX_TREE_DEPTH at $path")
                return
            }
            if (node.type !in VALID_NODE_TYPES) {
                errors.add("Unknown node type '${node.type}' at $path")
            }
            node.telemetryKeys.forEach { key ->
                if (key !in VALID_TELEMETRY_KEYS) {
                    errors.add("Unknown telemetry key '$key' at $path")
                }
            }
            node.controls.forEach { ctrl ->
                if (!isValidAction(ctrl.action, drawerKeys)) {
                    errors.add("Dead/unknown control action '${ctrl.action}' on '${ctrl.id}' at $path")
                }
            }
            if (node.drawerId.isNotBlank() && node.drawerId !in drawerKeys) {
                errors.add("Node drawerId '${node.drawerId}' not found in drawers at $path")
            }
            node.children.forEachIndexed { idx, child ->
                visit(child, depth + 1, "$path/${child.type}[$idx]")
            }
        }

        visit(spec.root, 0, "root")
        spec.drawers.forEach { (k, dNode) ->
            visit(dNode, 1, "drawers[$k]")
        }
        return errors
    }
}
