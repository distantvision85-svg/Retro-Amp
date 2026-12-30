package com.retroamp.player.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Declarative BLUEPRINT_V4.1 High-Craft Hardware Deck Architecture.
 *
 * Supports:
 * 1. 3-pass physical material shaders, directional lighting & sculpted bezel geometry (BlueprintV4LightingRig)
 * 2. Recursive composable layout tree (COLUMN, ROW, OVERLAY, SPLIT_STAGE, OVERLAY_HOST + 10 hardware leaves)
 * 3. Promoted flagship visualizer variants (WARP_PLASMA, MIRROR_LED_10, RADIAL_RING, CRT_WAVE, OSCILLOSCOPE, SPECTRUM_BARS)
 * 4. Optional clean transparent cutout slots (cutoutAssetKey + beatReactive) with zero static ghosts
 * 5. Shift-left UX & structural invariants (BlueprintV4Contract: zero dead controls, core reachability,
 *    zero orphan drawers, touch-target density cap, and unique IDs)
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

data class BlueprintV4AnchorRect(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float
) {
    fun isValid(): Boolean =
        x.isFinite() && y.isFinite() && w.isFinite() && h.isFinite() &&
            x in 0f..1f && y in 0f..1f && w > 0f && h > 0f &&
            (x + w) <= 1.001f && (y + h) <= 1.001f

    fun toJson(): JSONObject = JSONObject().apply {
        put("x", x.toDouble())
        put("y", y.toDouble())
        put("w", w.toDouble())
        put("h", h.toDouble())
    }

    companion object {
        fun fromJson(obj: JSONObject?): BlueprintV4AnchorRect? {
            if (obj == null) return null
            if (!obj.has("x") || !obj.has("y") || !obj.has("w") || !obj.has("h")) return null
            return BlueprintV4AnchorRect(
                x = obj.optDouble("x", 0.0).toFloat(),
                y = obj.optDouble("y", 0.0).toFloat(),
                w = obj.optDouble("w", 0.0).toFloat(),
                h = obj.optDouble("h", 0.0).toFloat()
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
    val weight: Float = 1f,
    val idleAssetKey: String = "",                    // optional HD transparent WebP/PNG button sprite (idle state)
    val activeAssetKey: String = ""                   // optional HD transparent WebP/PNG button sprite (active/playing state)
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("label", label)
        if (subLabel.isNotBlank()) put("subLabel", subLabel)
        put("action", action)
        put("accentRole", accentRole)
        put("weight", weight.toDouble())
        if (idleAssetKey.isNotBlank()) put("idleAssetKey", idleAssetKey)
        if (activeAssetKey.isNotBlank()) put("activeAssetKey", activeAssetKey)
    }

    companion object {
        fun fromJson(obj: JSONObject): BlueprintV4ControlBinding = BlueprintV4ControlBinding(
            id = obj.optString("id", "ctrl").trim().lowercase().ifBlank { "ctrl" },
            label = obj.optString("label", "").trim(),
            subLabel = obj.optString("subLabel", "").trim(),
            action = obj.optString("action", "PLAY_PAUSE").trim().uppercase(),
            accentRole = obj.optString("accentRole", "SECONDARY").trim().uppercase().ifBlank { "SECONDARY" },
            weight = obj.optDouble("weight", 1.0).toFloat().coerceIn(0.4f, 4f),
            idleAssetKey = obj.optString("idleAssetKey", "").trim().lowercase(),
            activeAssetKey = obj.optString("activeAssetKey", "").trim().lowercase()
        )
    }
}

data class BlueprintV4LayoutNode(
    val type: String,                                 // Containers: COLUMN, ROW, OVERLAY, SPLIT_STAGE, OVERLAY_HOST | Leaves: BULKHEAD_HEADER, VISUALIZER_WELL, TELEMETRY_CLUSTER, NOW_PLAYING_CONSOLE, TRANSPORT_DECK, AUDIO_COIL_MATRIX, QUEUE_DRAWER, ENGINEERING_BEZEL, ROTARY_KNOB, ANALOG_VU
    val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val weight: Float = 0f,
    val variant: String = "DEFAULT",                  // Visualizer: WARP_PLASMA, MIRROR_LED_10, RADIAL_RING, CRT_WAVE, OSCILLOSCOPE, SPECTRUM_BARS | Transport: PRIMARY_PILLS, SECONDARY_PILLS | Overlay alignment: CENTER, TOP_START, TOP_END, BOTTOM_START, BOTTOM_END
    val drawerId: String = "",                        // target drawer ID for OVERLAY_HOST or ENGINEERING_BEZEL
    val cutoutAssetKey: String = "",                  // optional clean transparent WebP mascot/emblem slot inside VISUALIZER_WELL
    val baseAssetKey: String = "",                    // optional HD chassis backdrop, knob base, or VU faceplate WebP/PNG
    val capAssetKey: String = "",                     // optional HD rotating knob cap WebP/PNG
    val aspectRatio: Float = 0f,                      // optional width/height ratio lock for ANCHORED_STAGE (e.g. 0.5625f)
    val anchorRect: BlueprintV4AnchorRect? = null,    // optional normalized (0..1) placement rect inside ANCHORED_STAGE
    val beatReactive: Boolean = false,                // pulses cutoutAssetKey or accent glow with live bass energy
    val telemetryKeys: List<String> = emptyList(),    // CORE_STABILITY, RESONANCE, AUDIO_FLUX, DB_GAIN, BITRATE, WARP_SPEED
    val emitterId: String = "",
    val shaderId: String = "",
    val actorId: String = "",
    val motion: List<BlueprintV5KineticBinding> = emptyList(),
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
        if (cutoutAssetKey.isNotBlank()) put("cutoutAssetKey", cutoutAssetKey)
        if (baseAssetKey.isNotBlank()) put("baseAssetKey", baseAssetKey)
        if (capAssetKey.isNotBlank()) put("capAssetKey", capAssetKey)
        if (aspectRatio > 0f) put("aspectRatio", aspectRatio.toDouble())
        if (anchorRect != null) put("anchorRect", anchorRect.toJson())
        if (beatReactive) put("beatReactive", true)
        if (emitterId.isNotBlank()) put("emitterId", emitterId)
        if (shaderId.isNotBlank()) put("shaderId", shaderId)
        if (actorId.isNotBlank()) put("actorId", actorId)
        if (motion.isNotEmpty()) {
            val arr = JSONArray()
            motion.forEach { arr.put(it.toJson()) }
            put("motion", arr)
        }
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
            val motionBindings = mutableListOf<BlueprintV5KineticBinding>()
            obj.optJSONArray("motion")?.let { arr ->
                for (i in 0 until arr.length()) {
                    BlueprintV5KineticBinding.fromJson(arr.optJSONObject(i))?.let { motionBindings.add(it) }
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
                cutoutAssetKey = obj.optString("cutoutAssetKey", "").trim().lowercase(),
                baseAssetKey = obj.optString("baseAssetKey", "").trim().lowercase(),
                capAssetKey = obj.optString("capAssetKey", "").trim().lowercase(),
                aspectRatio = obj.optDouble("aspectRatio", 0.0).toFloat().coerceAtLeast(0f),
                anchorRect = BlueprintV4AnchorRect.fromJson(obj.optJSONObject("anchorRect")),
                beatReactive = obj.optBoolean("beatReactive", false),
                emitterId = obj.optString("emitterId", "").trim(),
                shaderId = obj.optString("shaderId", "").trim(),
                actorId = obj.optString("actorId", "").trim(),
                motion = motionBindings,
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
    val motionRig: BlueprintV5MotionRig? = null,
    val root: BlueprintV4LayoutNode = defaultRoot(),
    val drawers: Map<String, BlueprintV4LayoutNode> = defaultDrawers(),
    val defaultDrawer: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("schemaVersion", schemaVersion)
        put("chassisStyle", chassisStyle)
        put("lighting", lighting.toJson())
        if (motionRig != null) put("motionRig", motionRig.toJson())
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
                    id = "hdr_main",
                    title = "ULTRA-AMP",
                    subtitle = "BLUEPRINT V4.1 // HARDWARE AUDIO ENGINE",
                    telemetryKeys = listOf("BITRATE")
                ),
                BlueprintV4LayoutNode(
                    type = "OVERLAY_HOST",
                    id = "main_stage_host",
                    weight = 1f,
                    children = listOf(
                        BlueprintV4LayoutNode(
                            type = "SPLIT_STAGE",
                            id = "split_hero",
                            variant = "WARP_PLASMA",
                            telemetryKeys = listOf("CORE_STABILITY", "RESONANCE", "AUDIO_FLUX", "DB_GAIN")
                        )
                    )
                ),
                BlueprintV4LayoutNode(
                    type = "NOW_PLAYING_CONSOLE",
                    id = "now_playing",
                    telemetryKeys = listOf("WARP_SPEED")
                ),
                BlueprintV4LayoutNode(
                    type = "TRANSPORT_DECK",
                    id = "primary_transport",
                    variant = "PRIMARY_PILLS",
                    controls = listOf(
                        BlueprintV4ControlBinding("prev", "PREV", "01-PREV", "PREV", "SECONDARY", 0.92f),
                        BlueprintV4ControlBinding("play", "PLAY / PAUSE", "02-PLAY", "PLAY_PAUSE", "HERO", 1.38f),
                        BlueprintV4ControlBinding("next", "NEXT", "03-NEXT", "NEXT", "SECONDARY", 0.92f)
                    )
                ),
                BlueprintV4LayoutNode(
                    type = "TRANSPORT_DECK",
                    id = "secondary_transport",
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
                    id = "footer_bezel",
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
                motionRig = BlueprintV5MotionRig.fromJson(obj.optJSONObject("motionRig")),
                root = if (rootObj != null) BlueprintV4LayoutNode.fromJson(rootObj) else defaultRoot(),
                drawers = if (drawerMap.isNotEmpty()) drawerMap else defaultDrawers(),
                defaultDrawer = obj.optString("defaultDrawer", "").trim().uppercase()
            )
        }
    }
}

/**
 * Shift-left runtime & unit-test contract validator for BLUEPRINT_V4.1 packs.
 * Enforces structural integrity, zero dead controls, core transport reachability,
 * zero orphan drawers, touch-target density caps, unique IDs, and valid material/lighting enums.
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
    val VALID_CONTAINERS = setOf("COLUMN", "ROW", "OVERLAY", "SPLIT_STAGE", "OVERLAY_HOST", "ANCHORED_STAGE")
    val VALID_LEAVES = setOf(
        "BULKHEAD_HEADER", "VISUALIZER_WELL", "TELEMETRY_CLUSTER",
        "NOW_PLAYING_CONSOLE", "TRANSPORT_DECK", "AUDIO_COIL_MATRIX",
        "QUEUE_DRAWER", "ENGINEERING_BEZEL", "ROTARY_KNOB", "ANALOG_VU",
        "SHADER_STAGE", "PARTICLE_EMITTER", "ACTOR_RIG"
    )
    val VALID_NODE_TYPES = VALID_CONTAINERS + VALID_LEAVES
    val VALID_VISUALIZER_VARIANTS = setOf(
        "DEFAULT", "WARP_PLASMA", "MIRROR_LED_10", "RADIAL_RING",
        "CRT_WAVE", "OSCILLOSCOPE", "SPECTRUM_BARS"
    )
    val VALID_TELEMETRY_KEYS = setOf(
        "CORE_STABILITY", "RESONANCE", "AUDIO_FLUX", "DB_GAIN", "BITRATE", "WARP_SPEED"
    )
    val VALID_BASE_ACTIONS = setOf(
        "PLAY_PAUSE", "PREV", "NEXT", "STOP_STANDBY",
        "SHUFFLE", "REPEAT", "CYCLE_EQ_PRESET", "TOGGLE_EQ",
        "CYCLE_SPEED", "TOGGLE_MUTE", "OPEN_FULLSCREEN_VIS", "OPEN_PRO_EQ",
        "OPEN_PREFS", "OPEN_SCANNER", "TOGGLE_TOOLS_DOCK",
        "TOGGLE_CHAT", "CLOSE_DRAWER", "CLOSE_APP"
    )
    val REQUIRED_CORE_ACTIONS = setOf("PLAY_PAUSE", "PREV", "NEXT")

    const val MAX_TREE_DEPTH = 6
    const val MAX_TRANSPORT_CONTROLS_PER_ROW = 6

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

        val seenActions = mutableSetOf<String>()
        val referencedDrawers = mutableSetOf<String>()
        if (spec.defaultDrawer.isNotBlank()) referencedDrawers.add(spec.defaultDrawer)
        val seenNodeIds = mutableSetOf<String>()
        val seenControlIds = mutableSetOf<String>()

        fun visit(node: BlueprintV4LayoutNode, depth: Int, path: String) {
            if (depth > MAX_TREE_DEPTH) {
                errors.add("Layout tree exceeds max depth $MAX_TREE_DEPTH at $path")
                return
            }
            if (node.type !in VALID_NODE_TYPES) {
                errors.add("Unknown node type '${node.type}' at $path")
            }
            if (node.id.isNotBlank() && !seenNodeIds.add(node.id)) {
                errors.add("Duplicate node id '${node.id}' at $path")
            }
            if (node.type == "VISUALIZER_WELL" || node.type == "SPLIT_STAGE") {
                if (node.variant !in VALID_VISUALIZER_VARIANTS) {
                    errors.add("Unsupported visualizer variant '${node.variant}' at $path")
                }
            }
            if (node.type == "TRANSPORT_DECK" && node.controls.size > MAX_TRANSPORT_CONTROLS_PER_ROW) {
                errors.add("TRANSPORT_DECK exceeds max $MAX_TRANSPORT_CONTROLS_PER_ROW controls (${node.controls.size}) at $path")
            }
            if (node.type == "ANCHORED_STAGE" && node.aspectRatio > 0f && (node.aspectRatio < 0.35f || node.aspectRatio > 2.5f)) {
                errors.add("ANCHORED_STAGE aspectRatio must be in 0.35..2.5 (got ${node.aspectRatio}) at $path")
            }
            node.anchorRect?.let { rect ->
                if (!rect.isValid()) {
                    errors.add("Invalid anchorRect (${rect.x}, ${rect.y}, ${rect.w}, ${rect.h}) out of 0..1 bounds at $path")
                }
            }
            node.telemetryKeys.forEach { key ->
                if (key !in VALID_TELEMETRY_KEYS) {
                    errors.add("Unknown telemetry key '$key' at $path")
                }
            }
            node.controls.forEach { ctrl ->
                if (!seenControlIds.add(ctrl.id)) {
                    errors.add("Duplicate control id '${ctrl.id}' at $path")
                }
                val normAct = ctrl.action.trim().uppercase()
                if (!isValidAction(normAct, drawerKeys)) {
                    errors.add("Dead/unknown control action '${ctrl.action}' on '${ctrl.id}' at $path")
                } else {
                    seenActions.add(normAct)
                    if (normAct.startsWith("OPEN_DRAWER:") || normAct.startsWith("TOGGLE_DRAWER:")) {
                        referencedDrawers.add(normAct.substringAfter(":").trim())
                    }
                }
            }
            if (node.drawerId.isNotBlank()) {
                if (node.drawerId !in drawerKeys) {
                    errors.add("Node drawerId '${node.drawerId}' not found in drawers at $path")
                } else {
                    referencedDrawers.add(node.drawerId)
                }
            }
            node.children.forEachIndexed { idx, child ->
                visit(child, depth + 1, "$path/${child.type}[$idx]")
            }
        }

        visit(spec.root, 0, "root")
        spec.drawers.forEach { (k, dNode) ->
            visit(dNode, 1, "drawers[$k]")
        }

        // Core transport reachability invariant
        REQUIRED_CORE_ACTIONS.forEach { req ->
            if (req !in seenActions) {
                errors.add("Missing required core transport action '$req'")
            }
        }
        // Zero orphan drawers invariant
        drawerKeys.forEach { dk ->
            if (dk !in referencedDrawers) {
                errors.add("Orphan unreferenced drawer '$dk'")
            }
        }
        // BLUEPRINT_V5 motion rig & kinetic binding budget invariants
        val allBindings = mutableListOf<BlueprintV5KineticBinding>()
        fun collectMotion(n: BlueprintV4LayoutNode) {
            allBindings.addAll(n.motion)
            n.children.forEach { collectMotion(it) }
        }
        collectMotion(spec.root)
        spec.drawers.values.forEach { collectMotion(it) }
        val rig = spec.motionRig
        if (rig != null || allBindings.isNotEmpty()) {
            errors.addAll(BlueprintV5MotionContract.validate(rig ?: BlueprintV5MotionRig(), allBindings))
        }
        return errors
    }
}
