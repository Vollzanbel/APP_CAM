package com.retrocam.app.ui.art

import androidx.compose.ui.graphics.Color
import com.retrocam.app.recipe.CameraSpec

/** Families of housings. They are general shapes; names, logos, and exact designs are left out on purpose. */
internal enum class Housing {
    RANGEFINDER, SLR, CARD, SLIDE, GRIP, BRIDGE, FLOPPY, POINT_SHOOT, CLAMSHELL, HALF_FRAME, POCKET, DISPOSABLE,
    TOY_ROLL, TOY_BOX, EYEBALL, FOLDING, WEDGE, INSTAX, TWIN_LENS, CUBE, HAND_CAMCORDER, SHOULDER_CAMCORDER, PHONE, SLIDER_PHONE,
}

/** What one camera looks like: its housing and the colors of the parts. */
internal data class CameraLook(
    val housing: Housing,
    /** Main color of the housing. */
    val body: Color,
    /** Leather, rubber, or the second color. */
    val skin: Color = Ink,
    /** Lens mount and small metal parts. */
    val trim: Color = Chrome,
    /** Size of the lens compared with the usual one. */
    val lens: Float = 1f,
    val coating: Color = BlueCoat,
)

internal val Ink = Color(0xFF1D1D1F)
internal val Soot = Color(0xFF2A2B2E)
internal val Chrome = Color(0xFFC9CBCD)
internal val Steel = Color(0xFF9EA3A8)
internal val Champagne = Color(0xFFCDBD9E)
internal val Bronze = Color(0xFF8C7A62)
private val Gunmetal = Color(0xFF5C6167)
private val White = Color(0xFFE9E7E1)
private val Tan = Color(0xFF9A6338)
private val DeepRed = Color(0xFF9E2B25)
private val SkyBlue = Color(0xFF7FA9C9)
private val Navy = Color(0xFF2C4460)
private val Rose = Color(0xFFDDA0AE)
private val Mint = Color(0xFF9CCBBE)
private val Teal = Color(0xFF2F8E8A)
private val Forest = Color(0xFF2F5A3E)
private val Sun = Color(0xFFF0B72B)
private val Tangerine = Color(0xFFD96A2B)
private val Lilac = Color(0xFFB9A5D0)

internal val BlueCoat = Color(0xFF4F8FD6)
internal val VioletCoat = Color(0xFF8E63D9)
internal val AmberCoat = Color(0xFFD9A04A)
internal val GreenCoat = Color(0xFF4FB58A)
internal val MagentaCoat = Color(0xFFC9558F)

internal object CameraLooks {

    private val looks: Map<String, CameraLook> = mapOf(
        "canon_powershot_sd1000" to CameraLook(Housing.CARD, Chrome, trim = Steel),
        "fujifilm_finepix_f31fd" to CameraLook(Housing.CARD, Steel, trim = Gunmetal, coating = GreenCoat),
        "sony_cyber_shot_dsc_t70" to CameraLook(Housing.SLIDE, Rose),
        "leica_m9" to CameraLook(Housing.RANGEFINDER, Gunmetal, Ink, Soot, coating = AmberCoat),
        "ricoh_gr_iii" to CameraLook(Housing.GRIP, Ink, Soot, Soot, lens = 0.82f, coating = GreenCoat),
        "fujifilm_x100v" to CameraLook(Housing.RANGEFINDER, Chrome, Ink, Chrome, lens = 0.9f, coating = VioletCoat),
        "canon_ae_1" to CameraLook(Housing.SLR, Chrome, Ink, Soot, coating = AmberCoat),
        "nikon_fm2" to CameraLook(Housing.SLR, Soot, Ink, Soot, coating = GreenCoat),
        "leica_m6" to CameraLook(Housing.RANGEFINDER, Ink, Ink, Soot, coating = VioletCoat),
        "contax_t2" to CameraLook(Housing.POINT_SHOOT, Champagne, trim = Bronze, coating = MagentaCoat),
        "olympus_mju_ii" to CameraLook(Housing.CLAMSHELL, Soot, trim = Steel),
        "olympus_pen_ee_3" to CameraLook(Housing.HALF_FRAME, Chrome, Color(0xFF4A5157), Chrome),
        "fujifilm_quicksnap_flash_400" to CameraLook(Housing.DISPOSABLE, Color(0xFF1F7A4C), White),
        "holga_120n" to CameraLook(Housing.TOY_ROLL, Ink, Soot, Soot, coating = VioletCoat),
        "lomo_lc_a" to CameraLook(Housing.POCKET, Ink, Soot, Steel, coating = MagentaCoat),
        "polaroid_sx_70" to CameraLook(Housing.FOLDING, Chrome, Tan, Ink),
        "fujifilm_instax_mini_90_neo_classic" to CameraLook(Housing.INSTAX, Tan, Chrome, Ink, lens = 0.86f),
        "hasselblad_500c_m" to CameraLook(Housing.CUBE, Chrome, Ink, Chrome, coating = VioletCoat),
        "sony_handycam_dcr_trv900" to CameraLook(Housing.HAND_CAMCORDER, Steel, Gunmetal, Ink),
        "apple_iphone_4" to CameraLook(Housing.PHONE, Ink, Steel, lens = 0.8f),
        "canon_powershot_g9" to CameraLook(Housing.GRIP, Ink, Soot, Gunmetal, coating = GreenCoat),
        "canon_powershot_s95" to CameraLook(Housing.CARD, Ink, trim = Soot, lens = 1.12f, coating = AmberCoat),
        "canon_ixy_digital_900_is" to CameraLook(Housing.CARD, Chrome, trim = Gunmetal, coating = VioletCoat),
        "canon_powershot_a590_is" to CameraLook(Housing.GRIP, Gunmetal, Ink, Steel),
        "casio_exilim_ex_z75" to CameraLook(Housing.CARD, SkyBlue, trim = Chrome),
        "casio_exilim_ex_s10" to CameraLook(Housing.CARD, DeepRed, trim = Steel, lens = 0.78f),
        "nikon_coolpix_s6900" to CameraLook(Housing.CARD, White, trim = Steel, coating = GreenCoat),
        "nikon_coolpix_p7000" to CameraLook(Housing.GRIP, Ink, Ink, Soot, lens = 1.05f, coating = AmberCoat),
        "nikon_coolpix_990" to CameraLook(Housing.BRIDGE, Gunmetal, Ink, Ink, lens = 0.86f),
        "panasonic_lumix_dmc_lx3" to CameraLook(Housing.GRIP, Chrome, Steel, Steel, lens = 1.06f, coating = VioletCoat),
        "panasonic_lumix_dmc_fx01" to CameraLook(Housing.CARD, Champagne, trim = Chrome),
        "kodak_easyshare_v570" to CameraLook(Housing.SLIDE, Soot, trim = Chrome),
        "kodak_easyshare_dx6490" to CameraLook(Housing.BRIDGE, Steel, Ink, Ink, lens = 1.12f, coating = GreenCoat),
        "samsung_nv10" to CameraLook(Housing.CARD, Ink, trim = Color(0xFF3F5F8F), coating = BlueCoat),
        "samsung_st550" to CameraLook(Housing.CARD, Tangerine, trim = Ink, lens = 0.94f),
        "pentax_optio_s" to CameraLook(Housing.CARD, Champagne, trim = Steel, lens = 0.8f),
        "pentax_optio_w60" to CameraLook(Housing.SLIDE, Navy),
        "olympus_xz_1" to CameraLook(Housing.GRIP, White, White, Steel, lens = 1.08f, coating = MagentaCoat),
        "olympus_camedia_c_5050_zoom" to CameraLook(Housing.BRIDGE, Ink, Soot, Soot, coating = AmberCoat),
        "fujifilm_finepix_z5fd" to CameraLook(Housing.SLIDE, DeepRed),
        "yashica_t4" to CameraLook(Housing.CLAMSHELL, Ink, trim = Soot, coating = MagentaCoat),
        "yashica_electro_35_gsn" to CameraLook(Housing.RANGEFINDER, Chrome, Ink, Soot, lens = 1.14f, coating = AmberCoat),
        "minolta_tc_1" to CameraLook(Housing.POINT_SHOOT, Steel, trim = Champagne, lens = 0.78f, coating = AmberCoat),
        "minolta_hi_matic_7sii" to CameraLook(Housing.RANGEFINDER, Ink, Ink, Soot, coating = GreenCoat),
        "minolta_freedom_escort" to CameraLook(Housing.CLAMSHELL, Color(0xFF8B8F94), trim = Soot),
        "pentax_espio_mini" to CameraLook(Housing.CLAMSHELL, Champagne, trim = Soot),
        "pentax_pc35af" to CameraLook(Housing.POINT_SHOOT, Ink, trim = Soot, coating = AmberCoat),
        "pentax_17" to CameraLook(Housing.HALF_FRAME, Gunmetal, Ink, Soot, coating = GreenCoat),
        "konica_big_mini_bm_201" to CameraLook(Housing.POINT_SHOOT, Soot, trim = Steel, lens = 0.84f),
        "konica_hexar_af" to CameraLook(Housing.RANGEFINDER, Soot, Ink, Soot, lens = 1.06f, coating = MagentaCoat),
        "nikon_l35af" to CameraLook(Housing.POINT_SHOOT, Ink, trim = Steel, lens = 1.1f, coating = AmberCoat),
        "nikon_35ti" to CameraLook(Housing.POINT_SHOOT, Color(0xFFB9AC98), trim = Steel, coating = GreenCoat),
        "canon_canonet_ql17_giii" to CameraLook(Housing.RANGEFINDER, Chrome, Ink, Chrome, lens = 1.08f, coating = VioletCoat),
        "canon_sure_shot_max" to CameraLook(Housing.CLAMSHELL, Color(0xFF3A3C40), trim = Ink),
        "olympus_xa" to CameraLook(Housing.CLAMSHELL, Ink, trim = Ink, lens = 0.84f, coating = GreenCoat),
        "ricoh_gr1v" to CameraLook(Housing.POINT_SHOOT, Color(0xFF26282B), trim = Gunmetal, lens = 0.8f, coating = GreenCoat),
        "rollei_35" to CameraLook(Housing.POCKET, Chrome, Ink, Chrome, coating = AmberCoat),
        "kodak_ektar_h35" to CameraLook(Housing.HALF_FRAME, Color(0xFF7D8F76), Color(0xFF3E4A3C), Ink),
        "olympus_pen_ft" to CameraLook(Housing.RANGEFINDER, Chrome, Ink, Soot, lens = 1.1f, coating = AmberCoat),
        "canon_demi_ee17" to CameraLook(Housing.HALF_FRAME, Chrome, DeepRed, Chrome, coating = AmberCoat),
        "kodak_funsaver" to CameraLook(Housing.DISPOSABLE, Sun, DeepRed),
        "ilford_hp5_plus_single_use_camera" to CameraLook(Housing.DISPOSABLE, White, Forest),
        "ilford_xp2_super_single_use_camera" to CameraLook(Housing.DISPOSABLE, White, Navy),
        "lomography_simple_use_reloadable_film_camera" to CameraLook(Housing.DISPOSABLE, Color(0xFFE8E2D4), Tangerine),
        "polaroid_sun_660_autofocus" to CameraLook(Housing.WEDGE, Soot, Color(0xFFB64A3A), Ink),
        "polaroid_spectra" to CameraLook(Housing.WEDGE, Gunmetal, Navy, Ink),
        "polaroid_now_gen_2" to CameraLook(Housing.WEDGE, White, Tangerine, Ink),
        "fujifilm_instax_wide_300" to CameraLook(Housing.INSTAX, Soot, Steel, Steel, lens = 1.14f),
        "fujifilm_instax_square_sq6" to CameraLook(Housing.INSTAX, Color(0xFFC2A48E), Chrome, Ink),
        "fujifilm_instax_mini_11" to CameraLook(Housing.INSTAX, SkyBlue, White, White),
        "lomography_diana_f_plus" to CameraLook(Housing.TOY_ROLL, Teal, Ink, Ink, coating = MagentaCoat),
        "lomography_la_sardina" to CameraLook(Housing.TOY_BOX, Navy, Chrome, Chrome),
        "camp_snap_camera" to CameraLook(Housing.TOY_BOX, Mint, White, Ink, lens = 0.8f),
        "nintendo_game_boy_camera" to CameraLook(Housing.EYEBALL, Color(0xFFB9B5AC), DeepRed, Ink),
        "sony_ericsson_k800i" to CameraLook(Housing.SLIDER_PHONE, Color(0xFF26364A), Steel),
        "nokia_n95" to CameraLook(Housing.SLIDER_PHONE, Bronze, Chrome),
        "nokia_n8" to CameraLook(Housing.PHONE, Tangerine, Ink, lens = 1.2f),
        "nokia_808_pureview" to CameraLook(Housing.PHONE, White, Ink, lens = 1.45f, coating = GreenCoat),
        "apple_iphone_3gs" to CameraLook(Housing.PHONE, White, Chrome, lens = 0.7f),
        "samsung_galaxy_s_ii" to CameraLook(Housing.PHONE, Ink, Soot, lens = 0.9f),
        "sony_cyber_shot_dsc_w55" to CameraLook(Housing.CARD, Navy, trim = Steel),
        "sony_cyber_shot_dsc_t7" to CameraLook(Housing.SLIDE, Chrome),
        "sony_mavica_mvc_fd7" to CameraLook(Housing.FLOPPY, Color(0xFFA9AEB4), Gunmetal, Ink),
        "canon_powershot_g10" to CameraLook(Housing.GRIP, Color(0xFF232427), Ink, Soot, lens = 1.04f, coating = AmberCoat),
        "canon_ixy_digital_110_is" to CameraLook(Housing.CARD, Lilac, trim = Chrome, lens = 0.92f),
        "fujifilm_finepix_f10" to CameraLook(Housing.CARD, Color(0xFFB4B8BC), trim = Chrome),
        "nikon_coolpix_s3300" to CameraLook(Housing.CARD, Color(0xFF7A4C8E), trim = Steel, lens = 0.9f),
        "casio_exilim_ex_z1080" to CameraLook(Housing.CARD, Soot, trim = Champagne),
        "olympus_mju_700" to CameraLook(Housing.CARD, Color(0xFF6E8FA8), trim = Chrome, lens = 0.94f),
        "ricoh_gr_digital_iii" to CameraLook(Housing.GRIP, Ink, Soot, Soot, lens = 0.86f, coating = VioletCoat),
        "sigma_dp1_merrill" to CameraLook(Housing.GRIP, Ink, Ink, Ink, lens = 1.12f, coating = GreenCoat),
        "fujifilm_x_pro1" to CameraLook(Housing.RANGEFINDER, Color(0xFF242527), Ink, Ink, lens = 1.02f, coating = GreenCoat),
        "sony_cyber_shot_dsc_rx100" to CameraLook(Housing.CARD, Color(0xFF222326), trim = Gunmetal, lens = 1.16f, coating = VioletCoat),
        "pentax_k1000" to CameraLook(Housing.SLR, Color(0xFFD3D3CF), Ink, Ink, coating = AmberCoat),
        "olympus_om_1" to CameraLook(Housing.SLR, Color(0xFF3A3B3E), Ink, Steel, lens = 0.94f, coating = VioletCoat),
        "rollei_rolleiflex_2_8f" to CameraLook(Housing.TWIN_LENS, Steel, Ink, Chrome, coating = AmberCoat),
        "mamiya_7" to CameraLook(Housing.RANGEFINDER, Color(0xFF6A6458), Ink, Ink, lens = 1.12f, coating = GreenCoat),
        "pentax_67" to CameraLook(Housing.SLR, Ink, Soot, Ink, lens = 1.12f, coating = MagentaCoat),
        "sony_handycam_dcr_vx1000" to CameraLook(Housing.SHOULDER_CAMCORDER, Gunmetal, Ink, Ink),
        "panasonic_ag_dvx100" to CameraLook(Housing.SHOULDER_CAMCORDER, Color(0xFF3B3E43), Ink, Ink, coating = MagentaCoat),
    )

    private val byType: Map<String, CameraLook> = mapOf(
        "compact_digital" to CameraLook(Housing.CARD, Chrome, trim = Steel),
        "compact_film" to CameraLook(Housing.POINT_SHOOT, Soot, trim = Steel),
        "slr_film" to CameraLook(Housing.SLR, Chrome, Ink, Soot),
        "half_frame" to CameraLook(Housing.HALF_FRAME, Chrome, Ink, Chrome),
        "disposable" to CameraLook(Housing.DISPOSABLE, Sun, DeepRed),
        "toy_lens" to CameraLook(Housing.TOY_ROLL, Ink, Soot, Soot),
        "instant" to CameraLook(Housing.WEDGE, White, Tangerine, Ink),
        "medium_format" to CameraLook(Housing.CUBE, Chrome, Ink, Chrome),
        "camcorder" to CameraLook(Housing.HAND_CAMCORDER, Steel, Gunmetal, Ink),
        "camera_phone" to CameraLook(Housing.PHONE, Ink, Steel),
    )

    private val coats = listOf(BlueCoat, VioletCoat, AmberCoat, GreenCoat, MagentaCoat)

    fun of(camera: CameraSpec): CameraLook = looks[camera.id] ?: run {
        val base = byType[camera.iconType] ?: byType.getValue("compact_digital")
        base.copy(coating = coats[camera.id.hashCode().mod(coats.size)])
    }

    /** Ids of the cameras that are drawn after their own model. */
    val known: Set<String> get() = looks.keys
}
