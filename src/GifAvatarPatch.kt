/*
 * GIF avatar (display-side substitution) — app-side hooks.
 *
 * Bundle integration of the v10 feature (device-verified 2026-12-01).
 * The extension side (GifAvatarStore / GifAvatarOverride / GifAvatarSettingsSection /
 * CurrentViewer) ships inside extensions/newx.mpe; this patch installs the app-side
 * call sites that feed it:
 *
 *  - MinimalUser (g5) and ProfileUser (i8) profileImageUrl getters consult
 *    GifAvatarOverride before returning the server URL.
 *  - ProfileUser constructors rewrite the stored URL for the signed-in accounts,
 *    so direct field readers see the substitution too.
 *  - The four direct `i8.g` field readers pass the value through
 *    GifAvatarOverride.substitute.
 *  - The timeline component (urt/c0) gains the piko$newxNotifyViewer bridge that
 *    pushes the viewer's user id into CurrentViewer (the upstream bundle only
 *    ships the pull-style piko$newxAccountId bridge).
 *
 * Anchors are the X 12.41.0-prod.01 class layouts, so this patch declares
 * compatibility with that version only.
 */

package app.crimera.patches.newx.misc.gifavatar

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.getReference
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation

private const val MINIMAL_USER = "Lcom/x/models/g5;"
private const val PROFILE_USER = "Lcom/x/models/i8;"
private const val USER_IDENTIFIER = "Lcom/x/models/gh;"
private const val TIMELINE_COMPONENT = "Lcom/x/urt/c0;"
private const val PROFILE_IMAGE_FIELD_NAME = "g"

private const val OVERRIDE_DESCRIPTOR =
    "Lapp/morphe/extension/newx/gifavatar/GifAvatarOverride;"
private const val RESOLVE_MINIMAL =
    "$OVERRIDE_DESCRIPTOR->resolveMinimal($MINIMAL_USER)Ljava/lang/String;"
private const val RESOLVE_PROFILE =
    "$OVERRIDE_DESCRIPTOR->resolveProfile($PROFILE_USER)Ljava/lang/String;"
private const val MINIMAL_IMAGE_FIELD = "$MINIMAL_USER->d:Ljava/lang/String;"
private const val PROFILE_IMAGE_FIELD = "$PROFILE_USER->g:Ljava/lang/String;"
private const val REWRITE_PROFILE =
    "$OVERRIDE_DESCRIPTOR->rewrite($PROFILE_USER)V"
private const val SUBSTITUTE_PROFILE =
    "$OVERRIDE_DESCRIPTOR->substitute(${PROFILE_USER}Ljava/lang/String;)Ljava/lang/String;"
private const val NOTIFY_VIEWER =
    "Lapp/morphe/extension/newx/timeline/CurrentViewer;->notifyAccount(J)V"
private const val NOTIFY_BRIDGE_NAME = "piko\$newxNotifyViewer"

private val COMPATIBILITY_GIF_AVATAR =
    Compatibility(
        name = "NewX",
        packageName = "com.twitter.android",
        apkFileType = ApkFileType.APKM,
        appIconColor = 0x000000,
        targets = listOf(AppTarget(version = "12.41.0-prod.01")),
    )

/**
 * Replaces a `String d()` profile-image getter whose whole body is
 * `iget-object` + `return-object` with a call to the extension resolver
 * (which returns the GIF URL for own accounts and the stored URL
 * otherwise). The replacement needs no extra registers, so the method's
 * register count is untouched.
 */
context(context: BytecodePatchContext)
private fun hookProfileImageGetter(
    classDescriptor: String,
    expectedFieldDescriptor: String,
    resolveDescriptor: String,
) {
    val clazz = context.mutableClassDefBy(classDescriptor)
    val candidates = clazz.methods.filter { method ->
        method.name == "d" &&
            method.returnType == "Ljava/lang/String;" &&
            method.parameterTypes.isEmpty()
    }
    if (candidates.size != 1) {
        throw PatchException(
            "GIF avatar: expected exactly one String d() getter in $classDescriptor, " +
                "found ${candidates.size}",
        )
    }
    val method = candidates.single()
    val implementation = method.implementation
        ?: throw PatchException("GIF avatar: getter in $classDescriptor has no implementation")
    val instructions = implementation.instructions.toList()
    if (instructions.size != 2 ||
        instructions[0].opcode != Opcode.IGET_OBJECT ||
        instructions[1].opcode != Opcode.RETURN_OBJECT
    ) {
        throw PatchException(
            "GIF avatar: getter body in $classDescriptor is not iget+return: " +
                instructions.map { it.opcode },
        )
    }
    val field = instructions[0].getReference<FieldReference>()
        ?: throw PatchException("GIF avatar: getter iget in $classDescriptor has no field reference")
    val fieldDescriptor = "${field.definingClass}->${field.name}:${field.type}"
    if (fieldDescriptor != expectedFieldDescriptor) {
        throw PatchException(
            "GIF avatar: getter in $classDescriptor reads $fieldDescriptor, " +
                "expected $expectedFieldDescriptor",
        )
    }

    method.removeInstructions(0, 2)
    method.addInstructions(
        0,
        """
        invoke-static {p0}, $resolveDescriptor
        move-result-object p0
        return-object p0
        """.trimIndent(),
    )
}

/** Inserts the constructor-tail rewrite call into both ProfileUser constructors. */
context(context: BytecodePatchContext)
private fun hookProfileUserConstructors() {
    val clazz = context.mutableClassDefBy(PROFILE_USER)
    var hooked = 0
    clazz.methods.filter { it.name == "<init>" }.forEach { method ->
        val implementation = method.implementation ?: return@forEach
        val instructions = implementation.instructions.toList()
        val writesProfileImage = instructions.any { instruction ->
            instruction.opcode == Opcode.IPUT_OBJECT &&
                instruction.getReference<FieldReference>()?.let { field ->
                    field.definingClass == PROFILE_USER &&
                        field.name == PROFILE_IMAGE_FIELD_NAME
                } == true
        }
        if (!writesProfileImage) return@forEach
        val returnIndices = instructions.withIndex()
            .filter { it.value.opcode == Opcode.RETURN_VOID }
            .map { it.index }
        if (returnIndices.size != 1) {
            throw PatchException(
                "GIF avatar: ProfileUser constructor has ${returnIndices.size} " +
                    "return-void instructions, expected 1",
            )
        }
        method.addInstructions(
            returnIndices.single(),
            "invoke-static {p0}, $REWRITE_PROFILE",
        )
        hooked++
    }
    if (hooked != 2) {
        throw PatchException(
            "GIF avatar: expected to hook 2 ProfileUser constructors, hooked $hooked",
        )
    }
}

/** Wraps the single direct `ProfileUser.g` read in each display class with substitute(). */
context(context: BytecodePatchContext)
private fun hookDirectProfileImageRead(classDescriptor: String) {
    val clazz = context.mutableClassDefBy(classDescriptor)
    var hooked = 0
    clazz.methods.forEach { method ->
        val implementation = method.implementation ?: return@forEach
        val instructions = implementation.instructions.toList()
        instructions.withIndex().forEach { (index, instruction) ->
            if (instruction.opcode != Opcode.IGET_OBJECT) return@forEach
            val field = instruction.getReference<FieldReference>() ?: return@forEach
            if (field.definingClass != PROFILE_USER ||
                field.name != PROFILE_IMAGE_FIELD_NAME
            ) {
                return@forEach
            }
            val twoReg = instruction as? TwoRegisterInstruction
                ?: throw PatchException(
                    "GIF avatar: iget in $classDescriptor is not a two-register instruction",
                )
            method.addInstructions(
                index + 1,
                """
                invoke-static {v${twoReg.registerB}, v${twoReg.registerA}}, $SUBSTITUTE_PROFILE
                move-result-object v${twoReg.registerA}
                """.trimIndent(),
            )
            hooked++
        }
    }
    if (hooked != 1) {
        throw PatchException(
            "GIF avatar: expected exactly one direct ProfileUser read in " +
                "$classDescriptor, hooked $hooked",
        )
    }
}

/**
 * Adds the push-style viewer bridge to the timeline component and calls it from the
 * constructor right after the viewer UserIdentifier field is stored.
 */
context(context: BytecodePatchContext)
private fun addViewerNotifyBridge() {
    val clazz = context.mutableClassDefBy(TIMELINE_COMPONENT)
    if (clazz.methods.any { it.name == NOTIFY_BRIDGE_NAME }) {
        throw PatchException("GIF avatar: $TIMELINE_COMPONENT already has $NOTIFY_BRIDGE_NAME")
    }
    val bridge = MutableMethod(
        ImmutableMethod(
            TIMELINE_COMPONENT,
            NOTIFY_BRIDGE_NAME,
            emptyList(),
            "V",
            AccessFlags.PUBLIC.value or AccessFlags.FINAL.value or AccessFlags.SYNTHETIC.value,
            null,
            null,
            ImmutableMethodImplementation(4, emptyList(), emptyList(), emptyList()),
        ),
    )
    clazz.methods.add(bridge)
    bridge.addInstructions(
        0,
        """
        iget-object v0, p0, $TIMELINE_COMPONENT->w:$USER_IDENTIFIER
        if-eqz v0, :piko_gif_notify_null
        iget-wide v1, v0, $USER_IDENTIFIER->a:J
        goto :piko_gif_notify_call
        :piko_gif_notify_null
        const-wide/16 v1, 0x0
        :piko_gif_notify_call
        invoke-static {v1, v2}, $NOTIFY_VIEWER
        return-void
        """.trimIndent(),
    )

    var hooked = 0
    clazz.methods.filter { it.name == "<init>" }.forEach { method ->
        val implementation = method.implementation ?: return@forEach
        val instructions = implementation.instructions.toList()
        instructions.withIndex().forEach { (index, instruction) ->
            if (instruction.opcode != Opcode.IPUT_OBJECT) return@forEach
            val field = instruction.getReference<FieldReference>() ?: return@forEach
            if (field.definingClass != TIMELINE_COMPONENT ||
                field.name != "w" ||
                field.type != USER_IDENTIFIER
            ) {
                return@forEach
            }
            val twoReg = instruction as? TwoRegisterInstruction
                ?: throw PatchException(
                    "GIF avatar: viewer field iput in $TIMELINE_COMPONENT " +
                        "is not a two-register instruction",
                )
            method.addInstructions(
                index + 1,
                "invoke-virtual {v${twoReg.registerB}}, " +
                    "$TIMELINE_COMPONENT->$NOTIFY_BRIDGE_NAME()V",
            )
            hooked++
        }
    }
    if (hooked != 1) {
        throw PatchException(
            "GIF avatar: expected exactly one viewer-field store in the timeline " +
                "component constructor, hooked $hooked",
        )
    }
}

@Suppress("unused")
val newXGifAvatarPatch =
    bytecodePatch(
        name = "NewX: GIF avatar",
        description =
            "Shows a locally picked GIF as your own profile avatar inside the app " +
                "(display-side substitution, per account). Server-side avatar is unchanged.",
    ) {
        compatibleWith(COMPATIBILITY_GIF_AVATAR)

        execute {
            hookProfileImageGetter(MINIMAL_USER, MINIMAL_IMAGE_FIELD, RESOLVE_MINIMAL)
            hookProfileImageGetter(PROFILE_USER, PROFILE_IMAGE_FIELD, RESOLVE_PROFILE)
            hookProfileUserConstructors()
            hookDirectProfileImageRead("Lcom/x/profile/header/p2;")
            hookDirectProfileImageRead("Lcom/x/profile/header/u6;")
            hookDirectProfileImageRead("Lcom/x/profile/miniprofile/s0;")
            hookDirectProfileImageRead("Lcom/x/repositories/list/g;")
            addViewerNotifyBridge()
        }
    }
