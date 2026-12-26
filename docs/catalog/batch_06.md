# Batch 06: 73 kamera tambahan (versi 0.15.0)

Batch ini menambah 73 kamera sehingga katalog berisi **173 kamera**. Isinya terutama jenis yang belum ada: kamera film 8 dan 16 mm, kamera layar lebar, kamera sinema digital, perekam kaset analog, SLR digital, panorama, format besar, film kupas, dan kamera yang titik gambarnya memang sedikit.

**Cara tampilan disusun.** Setiap kamera punya sumber tertulis yang menyebut sifat gambarnya. Sifat itu diterjemahkan ke `lookTags`, lalu angkanya diturunkan dari [look_tag_map.json](../../app/src/main/assets/look_tag_map.json) seperti pada batch sebelumnya. Yang tidak bisa diungkapkan dengan tag (goyangan rol film, garis video, lingkaran mata ikan) ditulis sebagai data kamera itu sendiri.

**Batasnya.** Tidak ada foto contoh yang diperiksa untuk batch ini, jadi menurut aturan [AUDIT.md](looks/AUDIT.md) semua kamera baru berstatus `confidenceLook: low` dan `calibrationStatus: draft`. Artinya: masuk akal menurut sumbernya, tetapi belum dibandingkan dengan foto asli dari kameranya.

## Kamera film gerak

| Kamera | Tahun | Bingkai | Arketipe | Yang ditiru | Sumber |
|---|---|---|---|---|---|
| Canon 814 XL-S | 1979 | 4:3 | `cine_film_small_gauge` | Super 8 dengan lensa f/1.4 yang kuat di cahaya redup, tetapi mudah silau | [filmkorn](https://www.filmkorn.org/super8data/database/cameras_list/cameras_canon/canon_814xl_s.htm), [Canon Camera Museum](https://global.canon/en/c-museum/product/cine302.html) |
| Braun Nizo S 800 | 1970 | 4:3 | `cine_film_small_gauge` | Super 8 berlensa Schneider Variogon: lebih tegas dan lebih tenang daripada Super 8 lain | [filmkorn](https://www.filmkorn.org/super8data/database/cameras_list/cameras_nizo/nizo_s800.htm), [museum-digital](https://st.museum-digital.de/pdf/object/1296.pdf?lang=en) |
| Kodak Super 8 (2024) | 2024 | 3:2 | `cine_film_small_gauge` | Super 8 baru dengan jendela film yang diperlebar menjadi 3:2 dan gerakan yang lebih tenang | [Newsshooter](https://www.newsshooter.com/?p=220793), [YMCinema](https://ymcinema.com/2024/02/23/kodak-super-8-camera-test-footage-and-insights/), [Kodak](https://kodak.com/en/motion/page/super-8-camera) |
| Bolex H16 | 1935 | 4:3 | `cine_film_small_gauge` | Kamera 16 mm berpegas yang diputar dengan tangan: gambar tegas, terang sedikit berkedip | [Érudit](https://erudit.org/en/books/encyclopedie-techniques-cinema/bolex/653li.pdf), [PremiumBeat](https://www.premiumbeat.com/blog/16mm-film-footage/) |
| Krasnogorsk-3 | 1971 | 4:3 | `cine_film_small_gauge` | 16 mm berpegas dari Uni Soviet: butiran khas, sorotan lembut, dan film yang mudah tergores | [Wikipedia](https://en.wikipedia.org/wiki/Krasnogorsk-3), [Camera Crate](https://cameracrate.com/the-krasnogorsk-3-the-peoples-16mm-film-camera-that-refuses-to-die/), [PremiumBeat](https://www.premiumbeat.com/blog/16mm-film-footage/) |
| LomoKino | 2011 | 14:5 | `toy_lomo_vignette` | Kamera film 35 mm yang diputar dengan engkol: bingkai sangat lebar, gambar lembut, langkahnya patah-patah | [Lomography](https://microsites.lomography.com/lomokino/features/), [DIY Photography](https://www.diyphotography.net/diyp-reviews-lomokino-analog-movie-maker/), [T3](https://www.t3.com/us/reviews/lomography-lomokino-review) |
| Arriflex 16SR | 1975 | 5:3 | `cinema_film_35mm` | Super 16 profesional: butiran terasa, rentang cahaya luas, dan bingkai yang stabil | [Wikipedia](https://en.wikipedia.org/wiki/Arriflex_16SR), [RedShark](https://www.redsharknews.com/production/item/4875-super-16-almost-gone-but-not-quite-forgotten) |
| Panavision Panaflex | 1972 | 12:5 | `cinema_film_35mm` | Kamera film 35 mm layar lebar dengan lensa anamorfik: lampu menjadi garis mendatar yang halus | [Wikipedia](https://en.wikipedia.org/wiki/Panavision_cameras), [Panavision](https://www.panavision.com/history), [StudioBinder](https://www.studiobinder.com/blog/what-is-an-anamorphic-lens-definition/) |

## Kamera sinema digital

| Kamera | Tahun | Bingkai | Arketipe | Yang ditiru | Sumber |
|---|---|---|---|---|---|
| ARRI ALEXA | 2010 | 16:9 | `digital_cinema` | Sorotan melandai sangat halus seperti film, kulit alami, bayangan tetap terbaca | [Noam Kroll](https://noamkroll.com/why-highlight-rolloff-matters-more-than-dynamic-range-which-affordable-cinema-camera-does-it-best/), [Frame.io](https://blog.frame.io/2024/06/10/arri-reveal-color-science-explained/), [No Film School](https://nofilmschool.com/2013/03/blackmagic-cinema-camera-red-epic-arri-alexa-raw-test-part-3-overexposure) |
| RED ONE | 2007 | 2:1 | `digital_cinema` | Gambar 4K yang bersih tanpa butiran, dengan sorotan yang lebih cepat habis | [StudioDaily](https://studiodaily.com/2007/11/review-red-one-digital-cinema-camera), [ProVideo Coalition](https://www.provideocoalition.com/mysterium-x_exposed_part_1/) |
| Blackmagic Pocket Cinema | 2013 | 16:9 | `digital_cinema` | Sensor seukuran Super 16 dengan tekstur organik yang mengingatkan pada film | [Noam Kroll](https://noamkroll.com/why-i-am-revisiting-blackmagics-original-1080p-pocket-cinema-camera/), [RedShark](https://www.redsharknews.com/production/item/5402-the-blackmagic-design-pocket-cinema-camera-was-a-design-classic) |
| Canon EOS C300 | 2012 | 16:9 | `digital_cinema` | Kamera dokumenter: derau halus seperti butiran dan kuat di cahaya redup | [EOSHD](https://www.eoshd.com/news/technical-analysis-of-the-new-canon-eos-c300/), [PetaPixel](https://petapixel.com/pixelmeter/canon-eos-c300/) |
| Sony HDW-F900 | 2000 | 16:9 | `digital_cinema` | Video HD 24p awal untuk layar lebar: tepi tegas khas video dan sorotan yang cepat putih | [Wikipedia](https://en.wikipedia.org/wiki/CineAlta), [RedShark](https://www.redsharknews.com/technology/item/2990-how-george-lucas-pioneered-the-use-of-digital-video-in-feature-films-with-the-sony-hdw-f900) |
| Sony VENICE | 2018 | 12:5 | `digital_cinema` | Kulit alami dan peralihan terang yang halus pada bingkai layar lebar | [Sony Cinematography](https://sony-cinematography.com/articles/the-new-venice-2-color-science-the-filmmakers-react/), [Sony](https://www.sony.jp/ls-camera/knowledge/pdf/S709-white-paper-180524.pdf) |

## Perekam kaset dan video kecil

| Kamera | Tahun | Bingkai | Arketipe | Yang ditiru | Sumber |
|---|---|---|---|---|---|
| JVC GR-C1 | 1984 | 4:3 | `camcorder_tape_analog` | Camcorder VHS-C pertama: warna kusam dan meleber, cahaya terang menyebar seperti susu | [Wikipedia](https://wikipedia.com/wiki/JVC_GR-C1), [digitalFAQ](https://www.digitalfaq.com/forum/vcr-repair/10698-jvc-s7900u-chroma.html), [VideoHelp](https://forum.videohelp.com/showthread.php?p=2726190) |
| Sony CCD-TR55 | 1989 | 4:3 | `camcorder_tape_analog` | Video8 seukuran paspor: sekitar 240 garis dengan warna yang lebih utuh daripada VHS | [Wikipedia](https://en.wikipedia.org/wiki/Hi8), [Capture](https://www.capture.com/blogs/insights/what-is-hi8-and-why-was-it-so-popular-in-the-90s), [VideoHelp](https://forum.videohelp.com/showthread.php?p=2801373) |
| Canon XL1 | 1997 | 4:3 | `camcorder_mini_dv_vhs` | MiniDV tiga sensor dengan lensa lepas-pasang: warna kaya dan kulit hangat | [Canon Camera Museum](https://global.canon/en/c-museum/product/dvc666.html), [The Digital Journalist](https://digitaljournalist.org/issue9712/canonxl1review.htm) |
| Panasonic AG-HVX200 | 2005 | 16:9 | `camcorder_mini_dv_vhs` | Camcorder HD 24p dengan kurva sinema: kontras lembut dan warna yang mendekati film | [DVinfo](https://www.dvinfo.net/forum/panasonic-p2hd-dvcpro-hd-camcorders/71962-hvx-film-look.html), [StudioDaily](https://www.studiodaily.com/2006/04/panasonic-ag-hvx200), [Wikibooks](https://en.wikibooks.org/wiki/Movie_Making_Manual/Cinematography/Cameras_and_Formats/AG-HVX200) |
| Flip Ultra | 2007 | 4:3 | `low_pixel_digital` | Video saku 640x480 satu tombol: agak buram, tetapi cerah dan cukup baik di ruangan | [Reviewed](https://reviewed.com/camcorders/content/pure-digital-flip-ultra-camcorder-review-33383), [Trusted Reviews](https://www.trustedreviews.com/reviews/flip-video-ultra) |
| Camp Snap CS-8 | 2025 | 4:3 | `ccd_dreamy_pastel` | Kamera video digital berbentuk Super 8 dengan warna bernuansa lama dari pabriknya | [Digital Camera World](https://www.digitalcameraworld.com/cameras/video-cameras/camp-snap-cs-8-review), [Tom's Guide](https://www.tomsguide.com/cameras-photography/camp-snap-cs-8-review), [PetaPixel](https://petapixel.com/2025/11/29/camp-snap-8-cs-8-review-pretty-but-preposterous/) |
| GoPro HERO3 | 2012 | 16:9 | `action_cam_wide` | Kamera aksi yang sangat lebar: garis melengkung, tajam, dan warna yang akurat | [Reviewed](https://www.reviewed.com/camcorders/content/gopro-hero3-black-edition-camcorder-review), [Engadget](https://www.engadget.com/2013-01-04-gopro-hd-hero3-black-edition-review.html), [Trusted Reviews](https://www.trustedreviews.com/reviews/gopro-hero3-black-edition-operation-software-still-imagevideo-quality-and-verdict-page-2) |

## SLR digital, rangefinder digital, dan mirrorless

| Kamera | Tahun | Bingkai | Arketipe | Yang ditiru | Sumber |
|---|---|---|---|---|---|
| Canon EOS 5D | 2005 | 3:2 | `dslr_digital` | Sensor sebesar film 35 mm dengan warna kulit hangat dan tekstur yang organik | [35mmc](https://www.35mmc.com/08/09/2018/canon-5d-classic-review-ray-goodwin/), [PetaPixel](https://petapixel.com/pixelmeter/canon-5d/), [Reviewed](https://www.reviewed.com/cameras/content/canon-eos-5d-digital-camera-review) |
| Canon EOS 5D Mark II | 2008 | 3:2 | `dslr_digital` | SLR yang membawa tampilan film ke video: warna pekat dan bayangan dalam | [Wikipedia](https://en.wikipedia.org/wiki/Canon_EOS_5D_Mark_II), [No Film School](https://nofilmschool.com/2009/12/dslr-aliasing-not-seeing-the-forest-for-the-trees), [ProLost](https://prolost.com/blog/2009/12/3/you-didnt-believe-me.html) |
| Nikon D40 | 2006 | 3:2 | `dslr_digital` | SLR pemula 6 megapiksel: terang, cerah, dan langsung jadi | [Reviewed](https://www.reviewed.com/cameras/reviews/nikon-d40-digital-camera-review), [DPReview](https://www.dpreview.com/reviews/nikond40/2) |
| Nikon D200 | 2005 | 3:2 | `pro_ccd_filmic` | SLR bersensor CCD 10 megapiksel dengan warna pekat dan butiran yang terasa | [DPReview](https://www.dpreview.com/reviews/nikond200) |
| Nikon D700 | 2008 | 3:2 | `dslr_digital` | Sensor 35 mm 12 megapiksel: derau seperti butiran film dan nada sedikit hangat | [MPB](https://www.mpb.com/en-us/content/kit-guides/review-nikon-d700-legendary-12-megapixel-dslr), [Luminous Landscape](https://luminous-landscape.com/nikon-d700-what-and-why/), [Trusted Reviews](https://www.trustedreviews.com/reviews/nikon-d700) |
| FinePix S5 Pro | 2007 | 3:2 | `pro_ccd_filmic` | Sensor Super CCD SR dengan rentang cahaya luas dan warna kulit yang halus | [DPReview](https://www.dpreview.com/reviews/fujifilms5pro/28), [Ken Rockwell](https://www.kenrockwell.com/fuji/s5.htm), [TechRadar](https://www.techradar.com/reviews/cameras-and-camcorders/cameras/digital-slrs-hybrids/fujifilm-finepix-s5-pro-71038/review) |
| Olympus E-1 | 2003 | 4:3 | `pro_ccd_filmic` | Sensor CCD Kodak 5 megapiksel: biru dalam dan warna yang pekat | [35mmc](https://35mmc.com/24/06/2024/olympus-e-1-review-down-the-kodak-ccd-rabbit-hole), [DPReview](https://www.dpreview.com/reviews/olympuse300/29), [Imaging Resource](https://www.imaging-resource.com/PRODS/E300/E30IMATEST.HTM) |
| Leica M8 | 2006 | 3:2 | `pro_ccd_filmic` | Sensor CCD Kodak yang peka inframerah: tajam, dan kain hitam bisa condong ke magenta | [DPReview](https://www.dpreview.com/reviews/leicam9), [L-Camera Forum](https://www.l-camera-forum.com/topic/196829-m8-vs-m9-color), [Luminous Landscape](https://luminous-landscape.com/leica-m9-first-look/) |
| Leica M Monochrom | 2012 | 3:2 | `pro_ccd_filmic` | Sensor tanpa penyaring warna: hitam putih sejak awal, sangat tajam dengan butiran yang halus | [DPReview](https://www.dpreview.com/?p=314031), [Amateur Photographer](https://amateurphotographer.com/review/leica-m-monochrom), [Reviewed](https://www.reviewed.com/cameras/content/leica-m-monochrom-digital-camera-review) |
| Epson R-D1 | 2004 | 3:2 | `pro_ccd_filmic` | Rangefinder digital pertama, dikokang seperti kamera film: 6 megapiksel yang lembut dan hangat | [MPB](https://www.mpb.com/en-us/content/kit-guides/how-does-the-2004-epson-r-d1-hold-up-against-modern-tech), [Luminous Landscape](https://www.luminous-landscape.com/epson-rd-1-lens-report/), [PetaPixel](https://petapixel.com/2026/05/20/reviewing-the-most-beautiful-digital-camera-ever-made-22-years-later/) |
| Fujifilm X half | 2025 | 3:4 | `filmic_digital_mirrorless` | Digital saku yang meniru kamera setengah bingkai: foto tegak dengan warna ala film | [DPReview](https://www.dpreview.com/reviews/2988698485), [Cameralabs](https://www.cameralabs.com/fujifilm-x-half-review/) |
| Nikon Zf | 2023 | 3:2 | `filmic_digital_mirrorless` | Tubuh ala tahun 1980-an dengan warna Nikon yang pekat dan detail modern | [DPReview](https://www.dpreview.com/reviews/3781743004/2), [Australian Photography](https://www.australianphotography.com/gear/review-nikon-zf), [PetaPixel](https://petapixel.com/pixelmeter/nikon-zf/) |
| Olympus PEN E-P1 | 2009 | 4:3 | `filmic_digital_mirrorless` | PEN digital pertama: warna cerah hangat langsung dari kamera | [DPReview](https://www.dpreview.com/reviews/olympusep1/29), [Trusted Reviews](https://www.trustedreviews.com/Olympus-Pen-E-P1-review), [Adorama](https://www.adorama.com/alc/camera-review-olympus-e-p1) |

## Digital generasi awal dan sensor kecil

| Kamera | Tahun | Bingkai | Arketipe | Yang ditiru | Sumber |
|---|---|---|---|---|---|
| Apple QuickTake 100 | 1994 | 4:3 | `low_pixel_digital` | Salah satu kamera digital berwarna pertama untuk umum: 640x480 dengan warna sejuk yang datar | [Cameralabs](https://www.cameralabs.com/apple-quicktake-100-retro-review/), [PetaPixel](https://petapixel.com/2025/06/07/the-life-death-and-legacy-of-apples-groundbreaking-quicktake-digital-camera), [Wikipedia](https://en.wikipedia.org/wiki/Apple_QuickTake) |
| Casio QV-10 | 1995 | 4:3 | `low_pixel_digital` | Kamera digital pertama dengan layar: 320x240, warna kusam, kotak-kotak pemampatan terlihat | [PetaPixel](https://petapixel.com/2012/09/05/casio-qv-10-the-first-digital-camera-that-offered-an-lcd-screen-and-live-view), [Digitalkamera-Museum](https://www.digitalkameramuseum.de/en/cameras/item/casio-qv-10), [Camera Legend](https://cameralegend.com/2016/01/15/the-casio-qv-10/) |
| Connectix QuickCam | 1994 | 4:3 | `low_pixel_digital` | Salah satu kamera komputer pertama: 320x240 dalam sedikit tingkat abu-abu | [Wikipedia](https://en.wikipedia.org/wiki/QuickCam), [HackerNoon](https://hackernoon.com/a-look-at-connectix-quickcam-one-of-the-first-webcams-in-the-world), [Tedium](https://tedium.co/2019/07/16/connectix-quickcam-history/) |
| Nintendo DSi | 2008 | 4:3 | `low_pixel_digital` | Kamera 0,3 megapiksel di konsol genggam: lembut, berbintik, dan cepat putih | [Kotaku](https://kotaku.com/dsi-camera-impressions-5075594), [bit-tech](https://www.bit-tech.net/reviews/gaming/nintendo/nintendo-dsi-review/2/), [bunnie studios](https://www.bunniestudios.com/blog/?p=275) |
| Kodak Charmera | 2025 | 4:3 | `low_pixel_digital` | Kamera gantungan kunci 1,6 megapiksel: seadanya, hangat, dan menyenangkan | [Digital Camera World](https://www.digitalcameraworld.com/cameras/compact-cameras/kodak-charmera-compact-camera-review-this-retro-key-ring-digicam-is-a-real-charmer), [Tom's Guide](https://www.tomsguide.com/cameras-photography/kodak-charmera-review), [PetaPixel](https://petapixel.com/pixelmeter/kodak-charmera/), [Wikipedia](https://en.wikipedia.org/wiki/Kodak_Charmera) |
| Cyber-shot DSC-F717 | 2002 | 4:3 | `ccd_compact_2000s` | Lensa Zeiss besar dengan badan yang bisa ditekuk: sangat tajam dan warna pekat | [DPReview](https://www.dpreview.com/reviews/sonydscf717), [Wikipedia](https://en.wikipedia.org/wiki/Sony_Cyber-shot_DSC-F717) |
| Minolta DiMAGE X | 2002 | 4:3 | `ccd_dreamy_pastel` | Kamera tipis berlensa lipat: kulit enak dilihat, langit mudah putih | [Imaging Resource](https://imaging-resource.com/PRODS/DX/DXPICS.HTM), [The Register](https://www.theregister.com/2005/01/25/review_konica_minolta_dimage_xg/) |
| Contax i4R | 2004 | 4:3 | `ccd_compact_2000s` | Kamera mungil berlensa Tessar: kontras tegas dengan bintik halus bahkan di bagian terang | [Wikipedia](https://en.wikipedia.org/wiki/Contax_i4R), [Impress Watch](https://dc.watch.impress.co.jp/cda/review/2005/02/08/897.html), [DPReview](https://www.dpreview.com/forums/thread/3431878) |
| Digital Harinezumi | 2009 | 4:3 | `toy_lomo_vignette` | Digital mungil seperti tabung film 110: warna berlebih, lembut, dan sorotan meluber | [Versluis](https://versluis.com/2011/07/my-personal-harinezumi-2-review), [Camera Legend](https://cameralegend.com/2017/01/14/the-digital-harinezumi-guru/), [Fstoppers](https://fstoppers.com/gear/digital-harinezumi-cheap-plastic-toy-camera-really-worth-500-562545) |

## Film 35 mm

| Kamera | Tahun | Bingkai | Arketipe | Yang ditiru | Sumber |
|---|---|---|---|---|---|
| Minolta X-700 | 1981 | 3:2 | `classic_35mm_slr` | SLR yang terkenal lewat lensa MD 50 mm: warna pekat dan kontras kuat | [Ken Rockwell](https://kenrockwell.com/minolta/700.htm), [Analog.Cafe](https://analog.cafe/r/minolta-x-700-film-camera-review-az9e), [35mmc](https://www.35mmc.com/02/09/2022/the-whole-roll-24-exp-hp5-minolta-x-700-minolta-md-50mm-f-1-7-by-robert-kapp/) |
| Nikon F3 | 1980 | 3:2 | `classic_35mm_slr` | SLR para jurnalis selama dua puluh tahun: tegas, netral, dan dapat diandalkan | [Casual Photophile](https://casualphotophile.com/2016/04/10/nikon-f3-camera-review/), [Ken Rockwell](https://kenrockwell.com/nikon/f3.htm), [Nikon](https://imaging.nikon.com/history/chronicle/rhnc03f3-e/index.htm) |
| Zenit-E | 1965 | 3:2 | `classic_35mm_slr` | SLR Soviet dengan lensa Helios 44-2: latar berputar, kontras rendah, mudah silau | [Phillip Reeve](https://phillipreeve.net/blog/?p=39997), [PentaxForums](https://www.pentaxforums.com/userreviews/KMZ-Helios-44-2-58mm-F-2-for-Pentax.html), [PetaPixel](https://petapixel.com/2016/10/28/swirling-background-cheap-shooting-40-vintage-soviet-lens/) |
| Leica M3 | 1954 | 3:2 | `classic_35mm_slr` | Rangefinder legendaris: gradasi halus dengan pendaran tipis dari lensa sezamannya | [PetaPixel](https://petapixel.com/leica-m3/), [35mmc](https://www.35mmc.com/02/02/2015/leica-m3/), [Shoot It With Film](https://shootitwithfilm.com/leica-m3-camera-review/) |
| Zorki-4 | 1956 | 3:2 | `classic_35mm_slr` | Rangefinder Soviet dengan lensa Jupiter-8: bernuansa kenangan, buramnya halus | [50mmf2](https://50mmf2.com/writings/jupiter-8-50mm-f2-ltm-lens-review), [35mmc](https://www.35mmc.com/14/07/2018/zeiss-planar-50mm-f-2-vs-jupiter-8-50mm-f-2-simon-king) |
| Argus C3 | 1939 | 3:2 | `classic_35mm_slr` | Si batu bata dari Amerika: lensa Cintar yang tajam dan kontras, dengan sedikit warna di tepi | [Casual Photophile](https://casualphotophile.com/2015/11/25/argus-c3-camera-review/), [Mike Eckman](https://mikeeckman.com/vintagecameras/argusc3/index.html), [Digital Camera World](https://www.digitalcameraworld.com/uk/cameras/film-cameras/this-american-made-camera-was-known-as-the-brick-but-still-some-two-million-photographers-bought-one) |
| Contax G2 | 1996 | 3:2 | `premium_point_shoot_35mm` | Lensa Zeiss Planar 45 mm: hangat, sangat jernih, dan benda terasa menonjol | [Lapse of the Shutter](https://www.lapseoftheshutter.com/contax-g2-vs-t2/), [PetaPixel](https://petapixel.com/2026/08/25/the-contax-g2-hype-is-warranted-this-camera-rocks/), [lens-db](https://lens-db.com/carl-zeiss-planar-t-45mm-f2-1994) |
| Olympus Trip 35 | 1967 | 3:2 | `premium_point_shoot_35mm` | Teman liburan tanpa baterai: tajam dengan kontras yang tertahan | [Ken Rockwell](https://kenrockwell.com/olympus/trip-35.htm), [35mmc](https://www.35mmc.com/05/05/2018/olympus-trip-35-review-2/), [Analog.Cafe](https://analog.cafe/r/olympus-trip-35-film-camera-review-qwrq) |
| Fujifilm Natura Black F1.9 | 2001 | 3:2 | `premium_point_shoot_35mm` | Kamera saku 24 mm f/1.9 untuk memotret di dalam ruangan tanpa kilat | [35mmc](https://www.35mmc.com/18/01/2019/fuji-natura-black-review/), [Casual Photophile](https://casualphotophile.com/2018/11/16/fujifilm-natura-s-black-f19-review/) |
| Vivitar Ultra Wide & Slim | 1990-an | 3:2 | `toy_lomo_vignette` | Kamera plastik 22 mm: sangat lebar, warna kuat, sudut gelap, dan suar lampu | [35mmc](https://www.35mmc.com/01/03/2016/modifying-shooting-vivitar-ultra-wide-and-slim/), [Casual Photophile](https://casualphotophile.com/2017/03/04/vivitar-ultra-wide-and-slim-camera-review-the-widest-toy-camera-around/), [Lomography](https://www.lomography.com/magazine/138407-la-sardina-vs-vivitar-ultra-wide-and-slim-part-1) |
| Lomography Fisheye No. 2 | 2006 | 3:2 | `toy_lomo_vignette` | Mata ikan 170 derajat: gambar menjadi lingkaran di tengah bingkai hitam | [TechRadar](https://www.techradar.com/reviews/cameras-and-camcorders/cameras/compact-cameras/lomography-fisheye-no-2-1089874/review/2), [Wikipedia](https://en.wikipedia.org/wiki/Fisheye_lens) |
| Golden Half | 2007 | 3:4 | `half_frame_35mm` | Setengah bingkai berlensa plastik: dua foto dalam satu bingkai, cerah dan bersudut gelap | [Versluis](https://www.versluis.com/2009/08/my-golden-half-a-camera-review/), [filmphotography.eu](https://filmphotography.eu/en/golden-half/) |
| Hasselblad XPan | 1998 | 19:7 | `panoramic_35mm` | Panorama 24x65 mm pada film biasa: jernih dan tajam dari sisi ke sisi | [Digital Camera World](https://www.digitalcameraworld.com/cameras/film-cameras/the-hasselblad-xpan-remembered-the-iconic-camera-that-lives-on-in-the-fujifilm-gfx100rf), [Blue Moon Camera](https://bluemooncamera.com/museum/exhibit/361/hasselblad-xpan/4745), [35mmc](https://www.35mmc.com/11/02/2017/hasselblad-xpan-review-2/) |
| Horizon 202 | 1989 | 12:5 | `panoramic_35mm` | Lensanya berputar saat memotret: 120 derajat, garis datar melengkung, mudah silau | [Wikipedia](https://en.wikipedia.org/wiki/Horizon_%28camera%29), [Kamerastore](https://kamerastore.com/blogs/posts/shooting-a-swing-lens-the-horizon-202), [PetaPixel](https://petapixel.com/2021/03/16/shooting-landscapes-with-the-horizon-202-panoramic-film-camera) |

## Kamera keluarga

| Kamera | Tahun | Bingkai | Arketipe | Yang ditiru | Sumber |
|---|---|---|---|---|---|
| Kodak Instamatic 104 | 1965 | 1:1 | `box_rollfilm` | Kamera keluarga berfilm kotak dengan kilat kubus: foto persegi yang hangat | [PetaPixel](https://petapixel.com/2016/08/13/joy-shooting-1965-kodak-instamatic-104-camera/), [Wikipedia](https://en.wikipedia.org/wiki/Instamatic), [Science Museum Group](https://collection.sciencemuseumgroup.org.uk/objects/co8208742/kodak-instamatic-104-camera) |
| Kodak Pocket Instamatic | 1972 | 4:3 | `box_rollfilm` | Film 110 yang sangat kecil: butiran besar dan cetakan yang kurang tajam | [Wikipedia](https://en.wikipedia.org/wiki/110_film), [Digital Camera World](https://www.digitalcameraworld.com/uk/features/110-cameras-the-rise-and-fall-of-little-film-format-that-made-photography-easy), [35mmc](https://www.35mmc.com/24/03/2026/new-adventures-in-lo-fi-with-110/) |
| Kodak Brownie Hawkeye | 1949 | 1:1 | `box_rollfilm` | Kamera kotak bakelit berlensa satu keping: tengah tajam, tepi meleleh lembut | [Schneidan](https://schneidan.com/2015/04/21/kodak-brownie-hawkeye-a-cube-of-art-deco-bakelite/), [Shoot It With Film](https://shootitwithfilm.com/kodak-brownie-hawkeye-vintage-camera-review/), [Mike Eckman](https://mikeeckman.com/kodak-brownie-hawkeye-flash-1950) |

## Format medium dan besar

| Kamera | Tahun | Bingkai | Arketipe | Yang ditiru | Sumber |
|---|---|---|---|---|---|
| Mamiya RB67 | 1970 | 5:4 | `medium_format_tlr_slr` | Kamera studio 6x7: kulit halus, gradasi panjang, dan latar yang lumer | [Photrio](https://www.photrio.com/forum/threads/mamiya-rb67-portrait-lens.119846/page-2), [Fstoppers](https://fstoppers.com/film/five-times-bigger-full-frame-fraction-cost-mamiya-rb67-452510?page=1), [Light Leaks](https://lightleakss.substack.com/p/pentax-6x7-vs-mamiya-rb67) |
| Yashica Mat-124G | 1970 | 1:1 | `medium_format_tlr_slr` | Kamera dua lensa 6x6: tajam dan lebih kontras daripada Rolleiflex | [KEH](https://www.keh.com/shop/blog/how-the-yashica-mat-124g-started-as-a-rolleiflex-copy-but-became-great-on-its-own/), [Dusty Grain](https://dustygrain.com/?p=4693) |
| Lubitel 166 | 1976 | 1:1 | `medium_format_tlr_slr` | Kamera dua lensa sederhana dari plastik: sudut lembut dan gelap, tepi sedikit berputar | [35mmc](https://www.35mmc.com/?p=111417), [Lomography](https://www.lomography.com/magazine/245325-lomopedia-lubitel-166-universal), [the3rs](https://www.the3rs.uk/?p=4578) |
| Fujifilm GW690 | 1978 | 3:2 | `medium_format_tlr_slr` | Rangefinder 6x9 raksasa: detail sangat halus untuk pemandangan | [Casual Photophile](https://casualphotophile.com/2016/10/31/fuji-gw690-medium-format-camera-review/), [35mmc](https://www.35mmc.com/12/01/2021/fuji-gw690iii-review-of-the-texas-leica/) |
| Graflex Speed Graphic | 1912 | 5:4 | `large_format_press` | Kamera pers 4x5 inci dengan lampu kilat besar: subjek terang, latar gelap, detail sangat halus | [Wikipedia](https://en.wikipedia.org/wiki/Speed_Graphic), [Digital Camera World](https://www.digitalcameraworld.com/au/cameras/film-cameras/this-7-pound-beast-was-once-the-press-photographers-favorite-camera-before-it-landed-a-surprising-role-in-star-wars) |

## Kamera instan

| Kamera | Tahun | Bingkai | Arketipe | Yang ditiru | Sumber |
|---|---|---|---|---|---|
| Polaroid Land 250 | 1967 | 4:3 | `instant_peel_apart` | Kamera lipat dengan film yang dikupas: tajam, kontras, dan warnanya benar | [Photrio](https://www.photrio.com/forum/threads/fuji-polaroid-peel-apart-pack-film-vs-integral-film.135709/), [Timeline of Historical Film Colors](https://filmcolors.org/timeline-entry/40127/), [Wikipedia](https://en.wikipedia.org/wiki/Instant_film) |
| Polaroid Go | 2021 | 1:1 | `instant_integral_vintage` | Instan persegi yang mungil: warna lama yang tidak selalu rata | [TechRadar](https://www.techradar.com/reviews/polaroid-go), [Digital Camera World](https://www.digitalcameraworld.com/au/reviews/polaroid-go-review) |
| Instax Mini Evo | 2021 | 3:4 | `instant_modern_instax` | Kamera instan digital: warna cerah dengan detail yang sederhana | [PetaPixel](https://petapixel.com/2022/01/07/instax-mini-evo-review-instant-film-fun-meets-bad-digital-camera), [Amateur Photographer](https://amateurphotographer.com/review/fujifilm-instax-mini-evo-review/) |
| Instax Mini Evo Cinema | 2026 | 3:4 | `instant_modern_instax` | Instan yang bisa merekam, dengan putaran zaman; di sini dipakai suasana film 8 mm tahun 1960-an | [Fujifilm](https://www.fujifilm.com/us/en/consumer/instax/cameras/minievocinema), [Fast Company](https://www.fastcompany.com/91471514/fujifilm-instax-mini-evo-cinema), [Digital Camera World](https://www.digitalcameraworld.com/au/cameras/instant-cameras/fujifilm-instax-mini-evo-cinema-review) |

## Ponsel berkamera

| Kamera | Tahun | Bingkai | Arketipe | Yang ditiru | Sumber |
|---|---|---|---|---|---|
| Sharp J-SH04 | 2000 | 3:4 | `early_camera_phone` | Salah satu ponsel berkamera pertama: sensornya hanya 110.000 titik gambar | [Wikipedia](https://en.wikipedia.org/wiki/J-SH04), [Mobile Phone Museum](https://mobilephonemuseum.com/phone-detail/j-phone-j-sh04), [SoftBank](https://www.softbank.jp/en/sbnews/entry/20211101_01) |
| Nokia 6600 | 2003 | 4:3 | `early_camera_phone` | Kamera 640x480 di ponsel gembul: lembut dan agak dingin | [Trusted Reviews](https://www.trustedreviews.com/reviews/nokia-6600), [Mobile-review](https://mobile-review.com/review/nokia-6600-en.shtml) |
| Motorola RAZR V3 | 2004 | 4:3 | `early_camera_phone` | Ponsel lipat tipis: 640x480 yang kusam dengan bayangan berlumpur | [PhoneArena](https://www.phonearena.com/phones/Motorola-RAZR-V3_id893/reviews), [GSMArena](https://m.gsmarena.com/motorola_v3x-review-73p4.php), [Phone Scoop](https://www.phonescoop.com/articles/article.php?a=46&p=1219) |
| iPhone 2G | 2007 | 4:3 | `early_camera_phone` | iPhone pertama, 2 megapiksel tanpa autofokus: lembut dan sederhana | [AV Club](https://www.avclub.com/the-original-iphone-s-camera-has-not-aged-well-1798251840), [PetaPixel](https://petapixel.com/2026/03/30/see-how-far-iphone-camera-performance-has-come-in-19-years), [GSMArena](https://www.gsmarena.com/apple_iphone-review-155p4.php) |

## Lima kamera lama yang ikut berubah

Kamera berikut sudah ada sejak awal, tetapi jumlah titik gambarnya belum ikut ditiru. Sekarang ditambahkan memakai angka dari sumber yang sudah tercatat di batch sebelumnya:

| Kamera | Yang ditambahkan |
|---|---|
| Game Boy Camera | 112 baris, empat tingkat abu-abu, dan pola titik |
| Sony Mavica MVC-FD7 | 480 baris dengan pemampatan JPEG yang terlihat |
| Sony DCR-TRV900, DCR-VX1000 | 480 baris video dengan warna yang lebih kasar daripada terangnya |
| Panasonic AG-DVX100 | sama, tetapi lebih halus |

Tampilan 95 kamera lama lainnya tidak disentuh.

## Yang sengaja dilewati

- **Contax N Digital dan Kodak DCS Pro**: sumber yang ditemukan tidak cukup menjelaskan sifat gambarnya.
- **Kamera drone dan kamera 360**: hasilnya ditentukan sudut pandang, bukan rupa gambarnya.
- **Varian yang hampir sama** (misalnya Leica M5, Nikon F4, Canon XL2): bedanya tidak akan terlihat di foto.
