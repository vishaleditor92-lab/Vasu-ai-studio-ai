package com.example.data.repository

import com.example.data.model.Video3DFormState
import com.example.data.model.Video3DOutputMode

internal object Video3DPromptBuilder {

    private fun styleCopyrightGuardrail(styleMode: String): String {
        return if (styleMode.contains("Pixar", ignoreCase = true)) {
            "Style note: Use a generic, original stylized 3D feature-animation aesthetic (expressive proportions, subsurface scattering, soft studio GI, tactile cloth/fur). Strictly create 100% original characters and worlds — NEVER mention, reference, or imitate copyrighted Pixar/Disney characters or franchises."
        } else {
            "Style note: Strictly apply authentic '$styleMode' rendering physics, shaders, textures, and cinematic lighting. Create 100% original characters and worlds with no copyrighted IP."
        }
    }

    private fun languageGuidance(language: String): String = when (language) {
        "Hindi" -> "Write scene notes, narration, and optional dialogue in natural Devanagari Hindi. ALWAYS write every 'Detailed English 3D Video Prompt' and technical 3D prompt strictly in crisp, cinematic English for maximum compatibility with external AI video tools."
        "Hinglish" -> "Write scene notes and optional dialogue in punchy, natural Hinglish (Roman script). ALWAYS write every 'Detailed English 3D Video Prompt' and technical 3D prompt strictly in crisp, cinematic English for maximum compatibility with external AI video tools."
        else -> "Write all scene plans, dialogue, and technical 3D video prompts in crisp, production-grade English."
    }

    fun buildTextTo3DPrompt(form: Video3DFormState): String {
        val sceneNum = form.sceneCount.filter { it.isDigit() }.toIntOrNull()?.coerceIn(3, 8) ?: 5
        val topic = form.topic.trim().ifBlank { "Original 3D animated short story" }
        val sceneDesc = form.sceneDescription.trim().ifBlank { "Auto-design an unforgettable cinematic 3D setting matching the topic" }
        val charDesc = form.characterDescription.trim().ifBlank { "Auto-design an original, expressive 3D main protagonist with consistent visual traits" }
        val bgDesc = form.backgroundDescription.trim().ifBlank { "Rich multi-layered 3D environment with foreground, midground, and atmospheric depth" }
        val actionDesc = form.action.trim().ifBlank { "Dynamic storytelling action arc with clear anticipation, motion, and emotional payoff" }

        val inputSummary = """
            You are a Senior 3D Animation Director, Look-Dev Artist, and AI Video Prompt Engineer at AI 3D Video Studio.
            ${styleCopyrightGuardrail(form.styleMode)}
            ${languageGuidance(form.language)}
            Never use markdown code fences inside card body text. Keep formatting ultra-clean, structured, and directly copy-ready.

            PROJECT SPECIFICATIONS:
            - 3D Style Mode: ${form.styleMode}
            - Video Topic: $topic
            - Scene Description: $sceneDesc
            - Character Description (Maintain strict visual consistency): $charDesc
            - Background / Environment: $bgDesc
            - Key Action / Motion: $actionDesc
            - Camera Movement: ${form.cameraMovement}
            - Lighting: ${form.lighting}
            - Mood: ${form.mood}
            - Target Duration: ${form.duration}
            - Aspect Ratio: ${form.aspectRatio}
            - Quality / Frame Rate Target: ${form.quality}
            - Scene Count: $sceneNum scenes
        """.trimIndent()

        return when (form.outputMode) {
            Video3DOutputMode.SCENE_PLAN -> """
                $inputSummary

                TASK: 3D Scene-by-Scene Animation Plan ($sceneNum Scenes)
                Return EXACTLY $sceneNum sections inside `sections`, named "Scene 1 — [Short Title]" through "Scene $sceneNum — [Short Title]".
                Every single scene card body MUST explicitly include ALL 11 labeled lines in order:
                - Scene Number: [1..$sceneNum]
                - Scene Duration: [e.g., 0:00–0:06 (6s)]
                - Environment: [Detailed 3D set, props, atmosphere, depth]
                - Character Actions: [Exact pose, facial expression, gesture, secondary motion]
                - Camera Angles: [Lens focal length, framing, angle]
                - Camera Movement: [Exact camera move path and speed]
                - Lighting: [Key, rim, bounce, volumetric rays, shadows]
                - Animation Description: [Keyframes, cloth/hair/particle physics, motion curve]
                - Sound Effect Suggestions: [Foley, ambience, risers, impacts]
                - Dialogue: [Natural line in ${form.language}, or "None (Visual storytelling)"]
                - Detailed English 3D Video Prompt: [One complete, rich, single-paragraph English prompt ready to paste into Google Flow, Veo, Runway, or Kling, explicitly specifying ${form.styleMode}, ${form.aspectRatio}, ${form.quality}, and exact character consistency]
            """.trimIndent()

            Video3DOutputMode.VIDEO_PROMPT -> """
                $inputSummary

                TASK: Master 3D Video Prompt Suite for External AI Video Generators
                Return EXACTLY 4 sections inside `sections`:
                1. heading: "Master 3D Video Prompt (English)" — One comprehensive, production-grade English prompt ready to paste directly into Google Flow, Veo, Runway, Kling, or Luma. MUST seamlessly integrate: 3D subject description, environment, character movement, object movement, camera movement (${form.cameraMovement}), lighting (${form.lighting}), depth of field & atmospheric depth, composition (${form.aspectRatio}), animation/physics details, cinematic render quality (${form.quality}), and strict character/style consistency instructions for ${form.styleMode}.
                2. heading: "Character & World Consistency Lock" — Copy-ready English consistency anchor block to prepend across follow-up shots so face, outfit, lighting, and shader style stay identical.
                3. heading: "Camera, Depth & Motion Breakdown" — Structured shot choreography detailing lens, foreground/midground/background parallax, character motion, object/particle physics, and lighting shifts.
                4. heading: "External Generator Settings & Negative Guidance" — Recommended aspect ratio (${form.aspectRatio}), pacing (${form.duration}), quality (${form.quality}), motion strength tips, and negative prompt keywords to avoid 3D artifacts/morphing.
            """.trimIndent()

            Video3DOutputMode.FULL_3D_PACK -> """
                $inputSummary

                TASK: Complete AI 3D Video Production Pack ($sceneNum Scenes + Master 3D Prompts)
                Keep each card crisp, rich, and copy-ready without filler so all cards generate cleanly.
                Return EXACTLY ${sceneNum + 2} sections inside `sections`:
                1. heading: "Master 3D Video Prompt (All-in-One English)" — A complete, standalone English 3D prompt integrating 3D subject, environment, character movement, object movement, camera movement (${form.cameraMovement}), lighting (${form.lighting}), depth, composition (${form.aspectRatio}), animation details, cinematic quality (${form.quality}), and consistency instructions for ${form.styleMode}.
                2. heading: "Character & Visual Consistency Lock" — Reusable English character + shader + lighting lock block to keep every scene visually coherent.
                3..${sceneNum + 2}. headings: "Scene 1 — [Title]" through "Scene $sceneNum — [Title]".
                EVERY scene card body MUST explicitly include:
                - Scene Number & Duration
                - Environment & Lighting
                - Character Actions & Animation Description
                - Camera Angle & Movement
                - Sound Effect Suggestions & Dialogue (${form.language} or None)
                - Detailed English 3D Video Prompt (complete copy-ready prompt for ${form.styleMode}, ${form.aspectRatio})
            """.trimIndent()
        }
    }

    fun buildImageTo3DVideoPrompt(form: Video3DFormState): String {
        val motion = form.imageMotionInstructions.trim().ifBlank {
            "Subtle cinematic breathing motion, gentle camera dolly-in, floating ambient particles, and dynamic rim-light shift"
        }
        val extraTopic = form.topic.trim().ifBlank { "Bring this still reference frame to life in 3D motion" }

        return """
            You are a Senior 3D VFX Director and Image-to-Video Prompt Engineer at AI 3D Video Studio.
            ${styleCopyrightGuardrail(form.styleMode)}
            ${languageGuidance(form.language)}
            Carefully analyze the attached reference image first — inspect the exact subject identity, pose, outfit, colors, materials, environment, lighting direction, depth layers, and framing.
            Preserve the visual identity of the reference image while animating it into a cinematic 3D video shot.
            Never add markdown code fences inside card body text.

            IMAGE-TO-3D-VIDEO INPUTS:
            - 3D Target Style: ${form.styleMode}
            - Creative Direction / Context: $extraTopic
            - User Motion Instructions: $motion
            - Camera Movement: ${form.cameraMovement}
            - Lighting Enhancement: ${form.lighting}
            - Mood: ${form.mood}
            - Target Duration: ${form.duration}
            - Aspect Ratio: ${form.aspectRatio}
            - Quality Target: ${form.quality}

            Return EXACTLY 4 sections inside `sections`:
            1. heading: "Reference Frame Analysis & Visual Lock" — Accurate breakdown of the uploaded image's main subject, textures, colors, depth planes, and exact visual anchors that must stay locked without morphing.
            2. heading: "Master Image-to-3D-Video Prompt (English)" — Complete, copy-ready English image-to-video prompt for Google Flow, Veo, Runway, Kling, or Luma specifying exact subject preservation, character movement, object/environment movement, camera movement (${form.cameraMovement}), lighting (${form.lighting}), depth parallax, ${form.styleMode}, ${form.aspectRatio}, and ${form.quality}.
            3. heading: "Camera, Depth & 3D Physics Choreography" — Second-by-second motion timeline across ${form.duration} covering camera path, parallax separation (foreground/midground/background), cloth/hair/particle physics, and lighting shifts.
            4. heading: "Audio, SFX & Export Tips" — Matched sound effects, ambient audio mood, and recommended motion-intensity settings to avoid distortion when animating this reference image.
        """.trimIndent()
    }

    fun buildCharacterSheetPrompt(
        conceptInput: String,
        roleInput: String,
        styleMode: String,
        language: String
    ): String {
        val concept = conceptInput.trim().ifBlank { "Original charismatic 3D animated short hero" }
        val role = roleInput.trim().ifBlank { "Main protagonist for viral 3D animated Shorts & Reels" }

        return """
            You are a Lead 3D Character Designer and Look-Development Artist at AI 3D Video Studio.
            ${styleCopyrightGuardrail(styleMode)}
            Write `name`, `appearance`, `clothing`, `personality`, and `voiceDescription` cleanly in $language (keep names memorable).
            Write `consistencyPrompt` and `imagePrompt` strictly in crisp, ultra-detailed English so creators can paste them directly into 3D image & video generators for character lock across every scene.
            Never use markdown code fences inside JSON string fields.

            CHARACTER BRIEF:
            - Character Concept / Idea: $concept
            - Story Role / World: $role
            - 3D Animation Style: $styleMode

            Populate EVERY field in the JSON schema richly:
            - name: Memorable original character name (and optional short epithet).
            - appearance: Detailed 3D physical traits (age feel, build, face shape, eyes, hair, skin/material shaders, distinctive visual signature).
            - clothing: Complete outfit breakdown, color palette, fabric/armor textures, footwear, and signature props/accessories.
            - personality: Core traits, emotional quirks, body language, and expressive habits.
            - voiceDescription: Voice tone, age timbre, energy, speaking rhythm, and accent/delivery cues.
            - consistencyPrompt: A compact, reusable English character-lock paragraph (3–5 rich visual anchor sentences) designed to be copied into every 3D scene prompt so the character stays 100% consistent.
            - imagePrompt: A complete English 3D character concept turnaround / hero portrait prompt specifying $styleMode, 3-point studio rim lighting, neutral dark studio backdrop, subsurface scattering, clean topology, and ultra-detailed materials.
        """.trimIndent()
    }
}
