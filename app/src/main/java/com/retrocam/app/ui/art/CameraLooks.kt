package com.retrocam.app.ui.art

import androidx.compose.ui.graphics.Color
import com.retrocam.app.recipe.CameraSpec

/** Families of housings. They are general shapes; names, logos, and exact designs are left out on purpose. */
internal enum class Housing {
    RANGEFINDER, SLR, CARD, SLIDE, GRIP, BRIDGE, FLOPPY, POINT_SHOOT, CLAMSHELL, HALF_FRAME, POCKET, DISPOSABLE,
    TOY_ROLL, TOY_BOX, EYEBALL, FOLDING, WEDGE, INSTAX, TWIN_LENS, CUBE, HAND_CAMCORDER, SHOULDER_CAMCORDER, PHONE, SLIDER_PHONE,
    PISTOL_GRIP, CINE_BOX, REEL_CAMERA, SHOULDER_FILM, CINEMA_BLOCK, STICK, ACTION, KEYCHAIN, WEBCAM, FLIP_PHONE, BAR_PHONE, ANTENNA_PHONE,
    SWIVEL, CONSOLE, SLIM, BRICK, DSLR, BARREL, PRESS, BOX, PANORAMA, SWING_LENS, PACK_FILM, INSTAMATIC,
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
        "canon_814_xl_s" to CameraLook(Housing.PISTOL_GRIP, Ink, Soot, Soot, lens = 1.12f, coating = AmberCoat),
        "braun_nizo_s800" to CameraLook(Housing.PISTOL_GRIP, Steel, Ink, Chrome, lens = 1.04f, coating = VioletCoat),
        "kodak_super_8_2024" to CameraLook(Housing.PISTOL_GRIP, Gunmetal, Ink, Soot, lens = 0.86f, coating = GreenCoat),
        "bolex_h16" to CameraLook(Housing.CINE_BOX, Chrome, Ink, Chrome, coating = VioletCoat),
        "krasnogorsk_3" to CameraLook(Housing.CINE_BOX, Gunmetal, Soot, Soot, lens = 1.04f, coating = AmberCoat),
        "lomography_lomokino" to CameraLook(Housing.CINE_BOX, Ink, Color(0xFF4A2F22), Chrome, lens = 0.62f, coating = MagentaCoat),
        "arriflex_16sr" to CameraLook(Housing.SHOULDER_FILM, Color(0xFF7D8B96), Color(0xFF55616B), Soot, coating = AmberCoat),
        "panavision_panaflex" to CameraLook(Housing.REEL_CAMERA, Soot, Color(0xFF34363A), Steel),
        "arri_alexa" to CameraLook(Housing.CINEMA_BLOCK, Color(0xFF7B8187), Ink, Steel, coating = GreenCoat),
        "red_one" to CameraLook(Housing.CINEMA_BLOCK, Soot, DeepRed, Soot, coating = AmberCoat),
        "blackmagic_pocket_cinema_camera" to CameraLook(Housing.GRIP, Ink, Soot, Gunmetal, lens = 0.92f, coating = AmberCoat),
        "canon_eos_c300" to CameraLook(Housing.CINEMA_BLOCK, Ink, Soot, Color(0xFFD8D5CC), lens = 0.88f, coating = VioletCoat),
        "sony_hdw_f900" to CameraLook(Housing.CINEMA_BLOCK, White, Gunmetal, Gunmetal),
        "sony_venice" to CameraLook(Housing.CINEMA_BLOCK, Color(0xFF46505A), Ink, Soot, lens = 1.06f, coating = MagentaCoat),
        "jvc_gr_c1" to CameraLook(Housing.SHOULDER_CAMCORDER, Soot, DeepRed, Ink, coating = VioletCoat),
        "sony_ccd_tr55" to CameraLook(Housing.HAND_CAMCORDER, Color(0xFF3A3C41), Ink, Soot, coating = MagentaCoat),
        "canon_xl1" to CameraLook(Housing.SHOULDER_CAMCORDER, White, DeepRed, Ink, coating = AmberCoat),
        "panasonic_ag_hvx200" to CameraLook(Housing.SHOULDER_CAMCORDER, Steel, Soot, Ink, coating = GreenCoat),
        "flip_ultra" to CameraLook(Housing.STICK, White, Ink, Chrome),
        "camp_snap_cs_8" to CameraLook(Housing.PISTOL_GRIP, Color(0xFFE2D9C6), Tan, Ink, lens = 0.80f, coating = MagentaCoat),
        "gopro_hero3" to CameraLook(Housing.ACTION, Soot, Steel, DeepRed, coating = GreenCoat),
        "canon_eos_5d" to CameraLook(Housing.DSLR, Soot, Ink, DeepRed, coating = AmberCoat),
        "canon_eos_5d_mark_ii" to CameraLook(Housing.DSLR, Color(0xFF26272A), Ink, Color(0xFFC23A2C), lens = 1.08f, coating = VioletCoat),
        "nikon_d40" to CameraLook(Housing.DSLR, Ink, Soot, Chrome, lens = 0.84f, coating = GreenCoat),
        "nikon_d200" to CameraLook(Housing.DSLR, Color(0xFF303236), Ink, Color(0xFFC9A24B), lens = 0.96f, coating = MagentaCoat),
        "nikon_d700" to CameraLook(Housing.DSLR, Color(0xFF212225), Ink, Color(0xFFD9B45C), lens = 1.04f, coating = GreenCoat),
        "fujifilm_finepix_s5_pro" to CameraLook(Housing.DSLR, Color(0xFF3A3D42), Ink, Teal, coating = VioletCoat),
        "olympus_e_1" to CameraLook(Housing.DSLR, Color(0xFF4A4D52), Soot, SkyBlue, lens = 0.92f, coating = AmberCoat),
        "leica_m8" to CameraLook(Housing.RANGEFINDER, Chrome, Ink, Soot, lens = 0.94f, coating = MagentaCoat),
        "leica_m_monochrom" to CameraLook(Housing.RANGEFINDER, Color(0xFF2E3033), Ink, Ink, lens = 0.98f, coating = Color(0xFF9BA1A8)),
        "epson_r_d1" to CameraLook(Housing.RANGEFINDER, Color(0xFF3B3D41), Ink, Chrome, lens = 0.88f, coating = GreenCoat),
        "fujifilm_x_half" to CameraLook(Housing.RANGEFINDER, Champagne, Color(0xFF3A332C), Chrome, lens = 0.78f, coating = GreenCoat),
        "nikon_zf" to CameraLook(Housing.SLR, Ink, Ink, Steel, lens = 1.06f, coating = AmberCoat),
        "olympus_pen_e_p1" to CameraLook(Housing.RANGEFINDER, White, Color(0xFFD9C9A8), Chrome, lens = 0.86f, coating = VioletCoat),
        "apple_quicktake_100" to CameraLook(Housing.BRICK, Color(0xFFA9A7A0), Color(0xFF8B8A85), Soot),
        "casio_qv_10" to CameraLook(Housing.SWIVEL, Color(0xFF8E9298), Color(0xFF5B5F66), Steel, coating = VioletCoat),
        "connectix_quickcam" to CameraLook(Housing.WEBCAM, Color(0xFFB7B9BC), Ink, Soot),
        "nintendo_dsi" to CameraLook(Housing.CONSOLE, SkyBlue, Color(0xFF23262B), Chrome),
        "kodak_charmera" to CameraLook(Housing.KEYCHAIN, Sun, DeepRed, Ink, coating = AmberCoat),
        "sony_cyber_shot_dsc_f717" to CameraLook(Housing.BARREL, Color(0xFF3A3C41), Ink, Gunmetal, coating = VioletCoat),
        "minolta_dimage_x" to CameraLook(Housing.SLIDE, Steel, trim = Gunmetal, coating = AmberCoat),
        "contax_i4r" to CameraLook(Housing.SLIM, White, DeepRed, Chrome, lens = 0.86f, coating = MagentaCoat),
        "superheadz_digital_harinezumi" to CameraLook(Housing.SLIM, Ink, Color(0xFF2D5E7A), Soot, lens = 0.92f, coating = AmberCoat),
        "minolta_x_700" to CameraLook(Housing.SLR, Soot, Ink, Ink, lens = 0.98f, coating = GreenCoat),
        "nikon_f3" to CameraLook(Housing.SLR, Color(0xFF212225), Ink, Chrome, lens = 1.04f, coating = MagentaCoat),
        "zenit_e" to CameraLook(Housing.SLR, Color(0xFFB4B5B2), Color(0xFF332C28), Steel, lens = 1.02f, coating = VioletCoat),
        "leica_m3" to CameraLook(Housing.RANGEFINDER, Color(0xFFD5D4CE), Color(0xFF2B2522), Chrome, lens = 0.90f),
        "zorki_4" to CameraLook(Housing.RANGEFINDER, Color(0xFFA9ABA6), Color(0xFF24211F), Steel, lens = 0.84f, coating = VioletCoat),
        "argus_c3" to CameraLook(Housing.RANGEFINDER, Color(0xFF6D655C), Color(0xFF231C18), Chrome, lens = 0.76f, coating = AmberCoat),
        "contax_g2" to CameraLook(Housing.RANGEFINDER, Champagne, Color(0xFF4A4238), Champagne, lens = 0.92f, coating = MagentaCoat),
        "olympus_trip_35" to CameraLook(Housing.HALF_FRAME, Color(0xFFD3D3CF), Ink, Chrome, lens = 1.04f, coating = VioletCoat),
        "fujifilm_natura_black" to CameraLook(Housing.POINT_SHOOT, Ink, trim = Gunmetal, lens = 0.92f, coating = VioletCoat),
        "vivitar_ultra_wide_slim" to CameraLook(Housing.TOY_BOX, Soot, Steel, Gunmetal, lens = 0.66f, coating = GreenCoat),
        "lomography_fisheye_2" to CameraLook(Housing.TOY_BOX, Ink, Sun, Chrome, lens = 1.36f, coating = VioletCoat),
        "superheadz_golden_half" to CameraLook(Housing.TOY_BOX, Color(0xFFE7DCC3), Tangerine, Chrome, lens = 0.84f, coating = MagentaCoat),
        "hasselblad_xpan" to CameraLook(Housing.PANORAMA, Color(0xFF55585C), Ink, Soot, coating = AmberCoat),
        "horizon_202" to CameraLook(Housing.SWING_LENS, Soot, Ink, Steel, coating = MagentaCoat),
        "kodak_instamatic_104" to CameraLook(Housing.INSTAMATIC, Chrome, Ink, Steel),
        "kodak_pocket_instamatic" to CameraLook(Housing.SLIM, Color(0xFF8F9296), Ink, Chrome, lens = 0.74f, coating = AmberCoat),
        "kodak_brownie_hawkeye" to CameraLook(Housing.BOX, Color(0xFF2B2422), Ink, Chrome),
        "mamiya_rb67" to CameraLook(Housing.CUBE, Ink, Soot, Soot, lens = 1.06f, coating = GreenCoat),
        "yashica_mat_124g" to CameraLook(Housing.TWIN_LENS, Ink, Soot, Soot, coating = GreenCoat),
        "lomo_lubitel_166" to CameraLook(Housing.TWIN_LENS, Color(0xFF3B3C3F), Color(0xFF2F2A27), Gunmetal, lens = 0.84f, coating = MagentaCoat),
        "fujifilm_gw690" to CameraLook(Housing.RANGEFINDER, Color(0xFF2B2D30), Soot, Ink, lens = 1.22f, coating = GreenCoat),
        "graflex_speed_graphic" to CameraLook(Housing.PRESS, Color(0xFF3A3330), Ink, Chrome, coating = AmberCoat),
        "polaroid_land_250" to CameraLook(Housing.PACK_FILM, Steel, Ink, Chrome),
        "polaroid_go" to CameraLook(Housing.WEDGE, White, DeepRed, Ink, coating = VioletCoat),
        "fujifilm_instax_mini_evo" to CameraLook(Housing.RANGEFINDER, Color(0xFF26272A), Color(0xFF3A2C24), Chrome, lens = 0.80f, coating = AmberCoat),
        "fujifilm_instax_mini_evo_cinema" to CameraLook(Housing.PISTOL_GRIP, Soot, Ink, Steel, lens = 0.92f, coating = AmberCoat),
        "sharp_j_sh04" to CameraLook(Housing.ANTENNA_PHONE, Color(0xFFD9DEE3), Steel, Chrome),
        "nokia_6600" to CameraLook(Housing.BAR_PHONE, Color(0xFFCFD3D6), Color(0xFF8E959B), Steel, coating = GreenCoat),
        "motorola_razr_v3" to CameraLook(Housing.FLIP_PHONE, Color(0xFFB4B8BD), Ink, Gunmetal),
        "apple_iphone_2007" to CameraLook(Housing.PHONE, Color(0xFFA9ADB1), Chrome, lens = 0.62f),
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
        "slr_digital" to CameraLook(Housing.DSLR, Soot, Ink, Chrome),
        "cine_film" to CameraLook(Housing.PISTOL_GRIP, Ink, Soot, Soot),
        "cinema_digital" to CameraLook(Housing.CINEMA_BLOCK, Gunmetal, Ink, Soot),
        "action_cam" to CameraLook(Housing.ACTION, Soot, Steel, Chrome),
        "panoramic" to CameraLook(Housing.PANORAMA, Gunmetal, Ink, Soot),
        "large_format" to CameraLook(Housing.PRESS, Soot, Ink, Chrome),
    )

    private val coats = listOf(BlueCoat, VioletCoat, AmberCoat, GreenCoat, MagentaCoat)

    fun of(camera: CameraSpec): CameraLook = looks[camera.id] ?: run {
        val base = byType[camera.iconType] ?: byType.getValue("compact_digital")
        base.copy(coating = coats[camera.id.hashCode().mod(coats.size)])
    }

    /** Ids of the cameras that are drawn after their own model. */
    val known: Set<String> get() = looks.keys
}
