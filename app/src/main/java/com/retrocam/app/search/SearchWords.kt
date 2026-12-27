package com.retrocam.app.search

import java.text.Normalizer
import java.util.Locale

/** The words of a text the way they are compared: without capitals, accents, and signs. */
internal fun wordsOf(text: String): List<String> =
    Normalizer.normalize(text.replace("'", "").replace("\u2019", ""), Normalizer.Form.NFD)
        .filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
        .lowercase(Locale.ROOT)
        .split(NoWord)
        .filter { it.isNotEmpty() }

private val NoWord = Regex("[^\\p{L}\\p{N}]+")

/** True when the words of [phrase] stand in this order somewhere in the list. */
internal fun List<String>.holds(phrase: List<String>): Boolean =
    (0..size - phrase.size).any { start -> phrase.indices.all { this[start + it] == phrase[it] } }

/** True when one letter more, less, or different, or two that changed places, make one word of the other. */
internal fun nearlyThe(word: String, other: String): Boolean {
    if (word == other) return true
    val (short, long) = if (word.length <= other.length) word to other else other to word
    if (long.length - short.length > 1) return false
    val start = short.commonPrefixWith(long).length
    if (short.length < long.length) return short.substring(start) == long.substring(start + 1)
    if (short.substring(start + 1) == long.substring(start + 1)) return true
    return start + 1 < short.length && short[start] == long[start + 1] && short[start + 1] == long[start] && short.substring(start + 2) == long.substring(start + 2)
}

/** What people write for the words of the recognition. */
internal object SearchWords {

    /** Words that only hold a sentence together. They count when they belong to a name, such as "Foto dari atas". */
    val FILLERS = setOf(
        "di", "ke", "dari", "dan", "dengan", "pada", "saat", "waktu", "ketika", "sama", "untuk", "ada", "adanya", "itu", "ini", "punya", "saya", "aku", "kami", "kita",
        "semua", "gambar", "cari", "carikan", "hari", "terbaru", "terakhir", "hasil", "lagi", "sedang", "sudah", "para", "sebuah", "seekor", "seorang", "beberapa", "banyak",
        "seperti", "paling", "bersama", "dekat", "atas", "bawah", "dalam", "luar", "depan", "belakang", "samping", "tengah", "antara",
        "the", "of", "in", "at", "on", "with", "and", "a", "my",
        // What comes after one of these is what somebody looks for.
        "warna", "paket", "tema",
    )
    val OR = setOf("atau", "or")
    val NOT = setOf("tanpa", "bukan", "selain", "without")

    val SPELLINGS = mapOf("kemaren" to "kemarin", "hr" to "hari", "mgg" to "minggu", "bln" to "bulan", "thn" to "tahun", "kmrn" to "kemarin", "berwarna" to "warna", "yg" to "yang", "dgn" to "dengan", "org" to "orang", "mlm" to "malam")

    /** Endings that change nothing about what is meant. */
    val ENDINGS = listOf("nya", "ku", "mu")

    /** [weak] ones are only a guess: the recognition knows men, but not which of them is a father. */
    class Same(val phrase: List<String>, val words: List<String>, val weak: Boolean)

    val same: List<Same> by lazy {
        SAME.lines().filter { it.isNotBlank() }.flatMap { line ->
            val (phrases, words) = line.split("=", "~").map { side -> side.split(",").map { it.trim() } }
            phrases.map { Same(wordsOf(it), words, weak = '~' in line) }
        }
    }

    private const val SAME = """
        cewek, perempuan, gadis, woman, girl = Wanita
        cowok, lelaki, laki laki, laki, man, boy = Pria
        ibu, mama, mamah, bunda, tante, bibi, mbak ~ Wanita
        ayah, bapak, papa, papah, om, paman, mas ~ Pria
        kakak, adik, saudara, sepupu ~ Orang
        anak, bocah, balita, anak anak, kid, kids, child = Anak kecil, Bayi
        kakek, nenek, orang tua, lanjut usia, manula = Lansia
        pacar, kekasih, couple, sejoli, suami istri = Pasangan
        teman, sahabat, kawan, rombongan, grup, group, kelompok, foto kelompok, keluarga besar, reuni, nongkrong = Foto bersama
        swafoto = Selfie
        muka, face = Wajah
        people, person, manusia = Orang
        hijab, jilbab, kerudung, berjilbab, berkerudung = Orang berhijab
        makeup, make up, rias, dandan = Riasan wajah
        ketawa, tertawa = Orang tertawa
        senyuman, tersenyum, smile = Senyum
        nikah, menikah, nikahan, kawinan, wedding, resepsi, akad nikah = Pernikahan, Pengantin
        prajurit, militer = Tentara
        cosplay = Kosplay
        murid, siswa, mahasiswa, anak sekolah = Pelajar
        pedagang, jualan = Penjual
        tukang, buruh = Pekerja
        ojek, ojol = Pengendara motor
        cat, meong = Kucing
        kitten = Anak kucing
        dog, guguk = Anjing
        puppy = Anak anjing
        binatang, satwa, fauna, animal, peliharaan = Hewan
        bird, unggas = Burung
        nuri, kakatua = Burung beo
        fish = Ikan
        kodok = Katak
        bekicot, keong = Siput
        tokek = Cicak
        macan = Harimau, Macan tutul
        nyamuk = Serangga
        marmut = Hamster
        makan, kuliner, food, masakan, santapan = Makanan, Orang makan, Makan bersama
        mie, bakmi, noodle, noodles, mie ayam = Mi
        mie goreng = Mi goreng
        mie instan, indomie = Mi instan
        nasgor = Nasi goreng
        sego, rice = Nasi
        bolu, tart, cake = Kue
        kue tart, kue ultah = Kue ulang tahun
        snack, camilan, cemilan = Keripik, Kue kering, Kue tradisional, Gorengan
        jajan, jajanan, street food = Jajanan pinggir jalan, Kue tradisional, Gorengan
        dessert = Makanan penutup
        seafood = Makanan laut
        fast food, junk food = Makanan cepat saji
        ice cream, gelato, eskrim = Es krim
        minum, drink = Minuman
        coffee, ngopi, espresso, latte, cappuccino = Kopi
        tea = Teh
        bubble tea = Boba
        soda = Minuman bersoda
        beer = Bir
        cocktail = Koktail
        alkohol, miras = Minuman keras, Bir, Wine
        bread = Roti
        fruit, buah buahan = Buah
        sayuran, sayur sayuran, sayur mayur = Sayur
        telor = Telur
        telur ceplok, telur dadar, telur mata sapi = Telur goreng
        cabe, lombok = Cabai
        timun = Mentimun
        strawberry = Stroberi
        blueberry = Beri
        bento, lunch box = Bekal
        bbq, panggangan = Barbeku
        flower, flowers, kembang = Bunga
        sunflower = Bunga matahari
        rose = Mawar
        bougenville = Bugenvil
        hydrangea = Hortensia
        lotus = Teratai
        tree, pepohonan = Pohon
        plant, tumbuhan = Tanaman
        kebun = Kebun bunga, Ladang, Kebun teh
        alam, nature, landscape, lanskap, panorama = Pemandangan alam
        pemandangan, view = Pemandangan alam, Pemandangan kota
        pegunungan, mountain, puncak = Gunung
        volcano = Gunung berapi
        rimba, forest, jungle = Hutan
        goa, cave = Gua
        camping, kemah, berkemah, tenda = Perkemahan
        hiking, mendaki gunung = Mendaki, Jalur setapak
        ocean, sea, samudra = Laut
        beach, pesisir, tepi laut = Pantai
        kali, river = Sungai
        lake, telaga = Danau
        waterfall, curug, coban = Air terjun
        renang, swimming = Berenang, Kolam renang
        snorkeling, diving = Bawah laut, Menyelam
        koral, karang = Terumbu karang
        snow = Salju
        rain, gerimis = Hujan
        cerah = Langit biru
        cloud, clouds, berawan = Awan
        purnama, moon = Bulan
        kilat = Petir
        rainbow = Pelangi
        berkabut, fog = Kabut
        milky way, galaksi = Bima Sakti
        star, stars = Bintang
        sunset, sunrise, matahari terbit, matahari tenggelam, terbenam, senja, petang, golden hour, twilight = Matahari terbenam, Langit senja
        gedung, building = Bangunan
        pencakar langit, skyscraper = Gedung tinggi
        kota, city, cityscape, perkotaan, skyline = Pemandangan kota, Jalan kota, Lampu kota
        kampung, pedesaan, perdesaan, village = Desa
        perumahan, kompleks = Permukiman
        mosque, musala, mushola, surau = Masjid, Dalam masjid
        church = Gereja, Dalam gereja
        temple, vihara, pura, klenteng = Kuil, Candi
        borobudur, prambanan = Candi
        tugu, monas = Monumen
        bridge = Jembatan
        station = Stasiun
        airport = Bandara
        mall = Mal
        minimarket, swalayan = Supermarket, Toko
        warteg, kedai = Warung
        cafe, coffee shop, kedai kopi, warung kopi = Kafe
        resto, rumah makan = Restoran
        jalan, jalanan, street, road = Jalan raya, Gang, Trotoar, Jalan tanah
        macet = Kemacetan
        lampu merah, traffic light = Lampu lalu lintas
        pom bensin, bensin = SPBU
        billboard, baliho, reklame = Papan iklan
        car, sedan = Mobil
        sepeda motor, motorcycle = Motor
        vespa = Skuter
        bike, bicycle = Sepeda
        gowes, sepedaan = Bersepeda
        kereta api, train, krl, mrt, lrt = Kereta
        airplane, plane, kapal terbang = Pesawat
        boat = Perahu
        ship = Kapal
        ambulan = Ambulans
        angkutan umum = Angkot, Bus
        andong, dokar = Delman
        pikap, pick up = Mobil bak
        ban = Roda
        ruang, interior, dalam ruangan, indoor = Ruangan
        wc = Toilet, Kamar mandi
        kitchen = Dapur
        office = Kantor
        gym, fitness = Ruang gym, Angkat beban
        perpus, library = Perpustakaan
        kasur, ranjang, bed = Tempat tidur
        almari = Lemari
        gorden, korden, hordeng = Tirai
        tv, teve = Televisi
        hape, ponsel, handphone, smartphone, telepon genggam, telepon seluler = HP
        telepon = HP, Telepon rumah
        pc = Komputer
        monitor = Layar komputer
        notebook = Laptop
        kamera, tustel = Kamera
        lensa = Lensa kamera
        headset = Headphone, Earphone
        earbud, tws = Earphone
        mic, mik = Mikrofon
        pengeras suara = Speaker
        playstation, nintendo, konsol, ps = Konsol game
        game, gim = Video game, Konsol game
        smartwatch = Jam pintar
        cctv = Kamera pengawas
        colokan = Stopkontak
        vinyl = Piringan hitam
        action figure, figurine, gundam = Figur
        diecast, hot wheels = Mobil mainan, Miniatur
        doll, teddy bear = Boneka
        barbie = Boneka orang
        toy, toys = Mainan
        kartun = Tokoh kartun
        superhero = Pahlawan super
        baju, busana, outfit, ootd, fashion = Pakaian
        kaos, t shirt = Kaus
        hoodie, sweater = Jaket
        dress = Gaun
        jeans = Celana
        sneakers, sneaker = Sepatu kets
        heels = Sepatu hak tinggi
        boots = Sepatu bot
        sendal = Sandal
        hat = Topi
        bag = Tas
        backpack, tas sekolah = Ransel
        sunglasses = Kacamata hitam
        arloji = Jam tangan
        lipstik, skincare = Kosmetik
        teks, text = Tulisan
        book, novel = Buku
        surat kabar = Koran
        nota, bon, kuitansi, kwitansi, tagihan = Struk
        duit = Uang
        ktp, kartu nama = Kartu, Dokumen
        menu = Daftar menu
        qr, qris, barcode = Kode QR
        kado = Hadiah
        presentasi, ppt = Tayangan presentasi
        catatan = Buku catatan, Tulisan tangan
        screenshot, tangkap layar, ss = Tangkapan layar
        seni, art, karya = Karya seni
        painting = Lukisan
        drawing = Sketsa, Ilustrasi
        street art = Mural, Grafiti
        statue, arca = Patung
        keramik, gerabah = Tembikar
        musik, music = Alat musik, Konser, Musisi
        guitar = Gitar
        pigura = Bingkai foto
        love, hati = Bentuk hati
        tumbler = Botol minum
        mug = Cangkir
        korek = Korek api
        olahraga, sport, sports = Kegiatan olahraga
        bola, football, soccer, futsal = Sepak bola, Bola
        basket = Bola basket
        voli = Bola voli
        badminton, bulutangkis = Bulu tangkis
        ping pong, pingpong = Tenis meja
        jogging, maraton, marathon = Lari
        surfing = Selancar
        mancing = Memancing
        billiard, bilyard = Biliar
        bowling = Boling
        skateboard = Papan luncur
        silat, karate, taekwondo = Bela diri
        boxing = Tinju
        lapangan = Lapangan olahraga
        trofi, medali = Piala
        ultah, birthday = Ulang tahun, Kue ulang tahun
        party = Pesta
        graduation = Wisuda
        idul fitri, idulfitri, hari raya = Lebaran
        christmas = Natal
        tahun baru, firework, fireworks, petasan = Kembang api
        demo, demonstrasi = Unjuk rasa
        ramai, crowd, kerumunan = Keramaian
        meeting = Rapat
        menari, tarian, dance = Penari
        nyanyi, bernyanyi = Penyanyi
        dinding = Tembok
        besi, metal = Logam
        wood = Kayu
        refleksi, pantulan = Pantulan air, Cermin
        motif, pattern = Pola
        malam, night = Malam hari
        bonfire = Api unggun
        light trail = Jejak cahaya
        macro, makro, close up, closeup, dari dekat = Jarak dekat
        potret, portrait = Potret setengah badan, Wajah
        silhouette = Siluet
        hitam putih, monokrom, monochrome, black and white, bw = Foto hitam putih
        aerial, dari udara = Foto udara
        dari belakang, punggung = Orang dari belakang
        luar ruangan, outdoor ~ Pemandangan alam, Pemandangan kota, Langit, Pohon, Jalan raya, Taman
        flat lay, flatlay, dari atas = Foto dari atas
        buram, kabur, blur = Foto buram
        gelap = Foto gelap
        collage = Kolase
    """
}
