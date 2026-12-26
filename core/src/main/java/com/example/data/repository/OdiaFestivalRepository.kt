package com.example.data.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.OdiaFestivalDao
import com.example.data.local.OdiaFestivalEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Repository for Odia Festivals & Cultural Dates in Balasore.
 *
 * Implements local Room Database caching for offline access, dynamic days-remaining
 * calculation based on calendar events, favorite starring, and automated periodic updates.
 */
class OdiaFestivalRepository private constructor(
    private val context: Context,
    private val dao: OdiaFestivalDao = AppDatabase.getInstance(context).odiaFestivalDao()
) {

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing = _isRefreshing.asStateFlow()

    private val _lastSyncTime = MutableStateFlow(getFormattedTime())
    val lastSyncTime = _lastSyncTime.asStateFlow()

    private val _autoUpdateCycle = MutableStateFlow(1)
    val autoUpdateCycle = _autoUpdateCycle.asStateFlow()

    /**
     * Reactive stream of all festivals ordered by days remaining.
     */
    val allFestivalsFlow: Flow<List<OdiaFestivalEntity>> = dao.getAllFestivalsFlow()

    /**
     * Reactive stream of user-starred festivals.
     */
    val starredFestivalsFlow: Flow<List<OdiaFestivalEntity>> = dao.getStarredFestivalsFlow()

    /**
     * Filter festivals by category.
     */
    fun getFestivalsByCategoryFlow(category: String): Flow<List<OdiaFestivalEntity>> {
        return if (category == "All" || category == "ସମସ୍ତ") {
            dao.getAllFestivalsFlow()
        } else {
            dao.getFestivalsByCategoryFlow(category)
        }
    }

    /**
     * Search festivals by title or venue.
     */
    fun searchFestivalsFlow(query: String): Flow<List<OdiaFestivalEntity>> {
        return dao.searchFestivalsFlow(query.trim())
    }

    /**
     * Master dataset of authentic Balasore and Odia festivals.
     */
    data class FestivalSeed(
        val festivalId: String,
        val titleEn: String,
        val titleOr: String,
        val monthPeriodEn: String,
        val monthPeriodOr: String,
        val odiaTithi: String,
        val venueEn: String,
        val venueOr: String,
        val category: String,
        val eventMonth: Int, // Calendar.MONTH (0-indexed)
        val eventDay: Int,
        val significanceEn: String,
        val significanceOr: String,
        val ritualsEn: String,
        val ritualsOr: String,
        val specialTransitEn: String,
        val specialTransitOr: String,
        val prasadSpecialty: String
    )

    private val festivalSeeds = listOf(
        FestivalSeed(
            festivalId = "chandaneswar_chadak",
            titleEn = "Chandaneswar Chadak Mela & Uda Yatra",
            titleOr = "ଚନ୍ଦନେଶ୍ୱର ଚଡ଼କ ମେଳା ଓ ଉଡ଼ା ଯାତ୍ରା",
            monthPeriodEn = "Chaitra (April)",
            monthPeriodOr = "ଚୈତ୍ର ମାସ (ଏପ୍ରିଲ)",
            odiaTithi = "ଚୈତ୍ର ଶୁକ୍ଳ ଚତୁର୍ଦ୍ଦଶୀ / ମହାବିଷୁବ ସଂକ୍ରାନ୍ତି",
            venueEn = "Chandaneswar Shiva Temple, Bhograi Block",
            venueOr = "ଚନ୍ଦନେଶ୍ୱର ଶୈବପୀଠ, ଭୋଗରାଇ ବ୍ଲକ",
            category = "Folk & Fair",
            eventMonth = Calendar.APRIL,
            eventDay = 14,
            significanceEn = "Over 100,000 Patuas observe 13 days of rigorous penance, walking on glowing fire embers and performing aerial pole swings to honor Lord Shiva.",
            significanceOr = "ଲକ୍ଷାଧିକ ଭକ୍ତ ଓ ପାଟୁଆ ନିଆଁ ଉପରେ ଚାଲି, କଣ୍ଟା ଉପରେ ଶୋଇ ଏବଂ ଉଡ଼ା କାଠରେ ଝୁଲି ପ୍ରଭୁ ଚନ୍ଦନେଶ୍ୱରଙ୍କ କଠୋର ବ୍ରତ ପାଳନ କରନ୍ତି।",
            ritualsEn = "Nia Chali (Fire Walk), Kanta Phoda (Thorn Bed), Uda Parba (Aerial Pole Swing)",
            ritualsOr = "ନିଆଁ ଚାଲି, କଣ୍ଟା ଫୋଡ଼ା, କାମିକା ବ୍ରତ, ଆକାଶ ଉଡ଼ା ପର୍ବ ଓ ଘେରା ନୃତ୍ୟ",
            specialTransitEn = "Special round-the-clock OSRTC and CRUT pilgrim shuttles from Baleshwar Railway Station & Jaleswar.",
            specialTransitOr = "ବାଲେଶ୍ୱର ରେଳ ଷ୍ଟେସନ ଓ ଜଳେଶ୍ୱରରୁ ସ୍ୱତନ୍ତ୍ର ସରକାରୀ ବସ୍ ଓ ଟୋଟୋ ସେବା ଉପଲବ୍ଧ।",
            prasadSpecialty = "ଶୀତଳ ଭୋଗ, ବେଲପତ୍ର, ଧୂପ ଓ ଥଣ୍ଡା ଦହି ପଣା"
        ),
        FestivalSeed(
            festivalId = "balaramgadi_boita_bandana",
            titleEn = "Balaramgadi Boita Bandana Maritime Regatta",
            titleOr = "ବଳରାମଗଡ଼ି ବୋଇତ ବନ୍ଦାଣ ଉତ୍ସବ",
            monthPeriodEn = "Kartika (November)",
            monthPeriodOr = "କାର୍ତ୍ତିକ ମାସ (ନଭେମ୍ବର)",
            odiaTithi = "କାର୍ତ୍ତିକ ପୂର୍ଣ୍ଣିମା (Kartika Purnima)",
            venueEn = "Balaramgadi Estuary / Budhabalanga Sea Mouth",
            venueOr = "ବଳରାମଗଡ଼ି ମୁହାଣ, ଚାନ୍ଦିପୁର ବେଳାଭୂମି ନିକଟ",
            category = "Maritime & Beach",
            eventMonth = Calendar.NOVEMBER,
            eventDay = 15,
            significanceEn = "Dawn maritime celebration where thousands launch miniature handcrafted boats with ghee lamps into the sea, commemorating ancient Kalinga maritime voyages to Bali & Sumatra.",
            significanceOr = "ପ୍ରାଚୀନ କଳିଙ୍ଗର ସାଧବ ପୁଅମାନଙ୍କ ସାମୁଦ୍ରିକ ବାଣିଜ୍ୟ ଯାତ୍ରା ସ୍ମୃତିରେ ବୁଢ଼ାବଳଙ୍ଗ ନଦୀ ମୁହାଣରେ ବୋଇତ ଭସା ଓ ଦୀପଦାନ।",
            ritualsEn = "Aa-Ka-Ma-Bai Chanting, Betel Leaf Offering, Sunrise Miniature Boat Launching",
            ritualsOr = "'ଆ-କା-ମା-ବୈ' ଗାନ, କଦଳୀ ପଟୁଆରେ ଘିଅ ଦୀପ ସ୍ଥାପନ ଓ ପ୍ରଭାତ ସ୍ନାନ",
            specialTransitEn = "Direct town shuttle buses and auto rickshaws connecting Baleshwar Town Hall to Balaramgadi Jetty.",
            specialTransitOr = "ବାଲେଶ୍ୱର ଫାନ୍ଦି ଛକ ଓ ଷ୍ଟେସନରୁ ବଳରାମଗଡ଼ି ଜେଟି ପର୍ଯ୍ୟନ୍ତ ସିଧାସଳଖ ଟାଉନ୍ ବସ୍।",
            prasadSpecialty = "ହବିଷ୍ୟ ଅନ୍ନ, ଖଇ, ମୁଆଁ ଓ କଦଳୀ ଭୋଗ"
        ),
        FestivalSeed(
            festivalId = "remuna_khirachora_chandan",
            titleEn = "Remuna Khirachora Chandan Yatra & Jhulan Utsav",
            titleOr = "ରେମୁଣା କ୍ଷୀରଚୋରା ଚନ୍ଦନ ଯାତ୍ରା ଓ ଝୁଲଣ",
            monthPeriodEn = "Baisakha - Jyestha (May - June)",
            monthPeriodOr = "ବୈଶାଖ - ଜ୍ୟେଷ୍ଠ (ମେ - ଜୁନ୍)",
            odiaTithi = "ଅକ୍ଷୟ ତୃତୀୟା ଠାରୁ ୨୧ ଦିନ ଚନ୍ଦନ ଚାପ",
            venueEn = "Khirachora Gopinath Temple, Remuna",
            venueOr = "ଶ୍ରୀ କ୍ଷୀରଚୋରା ଗୋପୀନାଥ ଦେବସ୍ଥଳୀ, ରେମୁଣା",
            category = "Temple Festival",
            eventMonth = Calendar.MAY,
            eventDay = 10,
            significanceEn = "Sacred 21-day festival where Lord Gopinatha is anointed with aromatic sandalwood paste and taken on evening boat cruises on the sacred Nanda Pokhari tank.",
            significanceOr = "ମାଧବେନ୍ଦ୍ର ପୁରୀଙ୍କ ଭକ୍ତି ପ୍ରେମରେ ପ୍ରଭୁ ଗୋପୀନାଥ କ୍ଷୀର ଚୋରି କରିଥିବା ପବିତ୍ର ସ୍ଥାନ। ୨୧ ଦିନ ଧରି ଚନ୍ଦନ ଚାପ ନୌକା ବିହାର।",
            ritualsEn = "Sandalwood Paste Anointing, Nanda Pokhari Swan Boat Cruise, Special Night Arati",
            ritualsOr = "ଶ୍ରୀଅଙ୍ଗେ ଚନ୍ଦନ ଲେପନ, ନନ୍ଦ ପୋଖରୀରେ ହଂସ ଚାପ ନୌକା ବିହାର ଓ ନିଶାର୍ଦ୍ଧ ଆଳତି",
            specialTransitEn = "City buses every 10 minutes from Remuna Golei on NH-16 to the temple gate.",
            specialTransitOr = "ରେମୁଣା ଗୋଲେଇ NH-16 ଠାରୁ ପ୍ରତି ୧୦ ମିନିଟରେ ସିଟି ଅଟୋ ଓ ବସ୍ ସେବା।",
            prasadSpecialty = "ଅମୃତ କେଳି କ୍ଷୀରି (Famous thick condensed milk pot)"
        ),
        FestivalSeed(
            festivalId = "nilagiri_makara_mela",
            titleEn = "Nilagiri Makara Mela & Tribal Archery Carnival",
            titleOr = "ନୀଳଗିରି ମକର ମେଳା ଓ ଧନୁର୍ବିଦ୍ୟା ମହୋତ୍ସବ",
            monthPeriodEn = "Magha (January)",
            monthPeriodOr = "ମାଘ ମାସ (ଜାନୁଆରୀ)",
            odiaTithi = "ମାଘ ମକର ସଂକ୍ରାନ୍ତି (Makara Sankranti)",
            venueEn = "Swarnachuda Hills & Nilagiri Jagannath Temple",
            venueOr = "ସ୍ୱର୍ଣ୍ଣଚୂଡ଼ ପାହାଡ଼ ପାଦଦେଶ, ନୀଳଗିରି",
            category = "Harvest & Agro",
            eventMonth = Calendar.JANUARY,
            eventDay = 14,
            significanceEn = "Historic cultural congregation featuring traditional Santhal tribal archery competitions, Chhau folk dances, and sacred Makara Chaula offerings.",
            significanceOr = "ସ୍ୱର୍ଣ୍ଣଚୂଡ଼ ପାହାଡ଼ ପାଦଦେଶରେ ଆଦିବାସୀ ସାନ୍ତାଳୀ ଧନୁତୀର ପ୍ରତିଯୋଗିତା, ଛଉ ନୃତ୍ୟ ଓ ମକର ଚାଉଳ ଭୋଗ।",
            ritualsEn = "Makara Chaula Naivedya, Royal Temple Pahi Procession, Archery Duels",
            ritualsOr = "ମକର ଚାଉଳ ନୈବେଦ୍ୟ, ରାଜବାଟୀ ପହି ଶୋଭାଯାତ୍ରା ଓ ତୀରନ୍ଦାଜି ପ୍ରଦର୍ଶନ",
            specialTransitEn = "High-frequency mini buses connecting Sahadevkhunta Bus Terminal to Nilagiri Town.",
            specialTransitOr = "ସହଦେବଖୁଣ୍ଟା ବସ୍ ଟର୍ମିନାଲରୁ ନୀଳଗିରି ସିଧାସଳଖ ମିନି ବସ୍।",
            prasadSpecialty = "ମକର ଚାଉଳ (Rice, coconut, cottage cheese & fruit blend)"
        ),
        FestivalSeed(
            festivalId = "chandipur_beach_festival",
            titleEn = "Chandipur Golden Beach Festival & Maritime Expo",
            titleOr = "ଚାନ୍ଦିପୁର ସୁବର୍ଣ୍ଣ ବେଳାଭୂମି ମହୋତ୍ସବ",
            monthPeriodEn = "Pausha (January)",
            monthPeriodOr = "ପୌଷ ମାସ (ଜାନୁଆରୀ)",
            odiaTithi = "ପୌଷ ପୂର୍ଣ୍ଣିମା ଶୀତକାଳୀନ ମହୋତ୍ସବ",
            venueEn = "Chandipur Beach Promenade & Defense Hub",
            venueOr = "ଚାନ୍ଦିପୁର ବେଳାଭୂମି ପ୍ରମୋନାଡ୍",
            category = "Maritime & Beach",
            eventMonth = Calendar.JANUARY,
            eventDay = 22,
            significanceEn = "5-day tourism festival featuring international sand art installations, DRDO missile pavilion, cultural Odissi evenings, and coastal kite flying.",
            significanceOr = "ବାଲୁକା କଳା ପ୍ରଦର୍ଶନୀ, DRDO କ୍ଷେପଣାସ୍ତ୍ର ମଡେଲ ପ୍ୟାଭିଲିୟନ, ଓଡ଼ିଶୀ ନୃତ୍ୟ ସନ୍ଧ୍ୟା ଓ ସମୁଦ୍ର ମାଛ ଉତ୍ସବ।",
            ritualsEn = "Sand Art Tributes, Evening Cultural Stage, Defense Heritage Exhibition",
            ritualsOr = "ବାଲୁକା ଶିଳ୍ପ ପ୍ରତିଯୋଗିତା, ଆତସବାଜି ପ୍ରଦର୍ଶନ ଓ ସାଂସ୍କୃତିକ କାର୍ଯ୍ୟକ୍ରମ",
            specialTransitEn = "Express tourist shuttles operating every 15 minutes between Baleshwar Railway Station and Chandipur.",
            specialTransitOr = "ବାଲେଶ୍ୱର ଷ୍ଟେସନରୁ ଚାନ୍ଦିପୁର ପ୍ରତି ୧୫ ମିନିଟରେ ସ୍ୱତନ୍ତ୍ର ଟୁରିଷ୍ଟ ସଟଲ୍ ବସ୍।",
            prasadSpecialty = "ସାମୁଦ୍ରିକ ଖାଦ୍ୟ ମେଳା, ବାଲେଶ୍ୱରୀୟ ରସାବଳି ଓ ଛେନାଝିଲି"
        ),
        FestivalSeed(
            festivalId = "panchalingeswar_jagar",
            titleEn = "Panchalingeswar Maha Shivaratri Jagar Mela",
            titleOr = "ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ମହାଶିବରାତ୍ରି ଜାଗର ମେଳା",
            monthPeriodEn = "Phalguna (March)",
            monthPeriodOr = "ଫାଲ୍ଗୁନ ମାସ (ମାର୍ଚ୍ଚ)",
            odiaTithi = "ଫାଲ୍ଗୁନ କୃଷ୍ଣ ଚତୁର୍ଦ୍ଦଶୀ (Maha Shivaratri)",
            venueEn = "Panchalingeswar Hill Perennial Stream, Nilagiri",
            venueOr = "ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ପ୍ରାକୃତିକ ଝରଣା ପୀଠ",
            category = "Temple Festival",
            eventMonth = Calendar.MARCH,
            eventDay = 8,
            significanceEn = "Night-long hill festival where devotees touch the 5 naturally submerged rock Shiva Lingas under flowing mountain spring water and watch the Mahadipa climb.",
            significanceOr = "ପାହାଡ଼ର ସ୍ୱଚ୍ଛ ଝରଣା ଜଳରେ ନିମଗ୍ନ ୫ଟି ଶିବଲିଙ୍ଗଙ୍କ ପବିତ୍ର ସ୍ପର୍ଶ ଦର୍ଶନ ଓ ପାହାଡ଼ ଶୀର୍ଷରେ ମହାଦୀପ ଉଠାଣ।",
            ritualsEn = "Stream Jalabhisheka, Night-long Jagar Fasting, Midnight Mahadipa Rising",
            ritualsOr = "ଝରଣା ଜଳରେ ଜଳାଭିଷେକ, ରାତ୍ରି ଉଜାଗର ଓ ମଧ୍ୟରାତ୍ରିରେ ମହାଦୀପ ଉଠାଣ",
            specialTransitEn = "Special night buses and hill sumos from Sergarh Toll Chhak and Baleshwar Junction.",
            specialTransitOr = "ସେରଗଡ଼ ଟୋଲ୍ ଗେଟ୍ ଓ ବାଲେଶ୍ୱରରୁ ସାରାରାତି ସ୍ୱତନ୍ତ୍ର ବସ୍ ଓ ମ୍ୟାକ୍ସି କ୍ୟାବ୍।",
            prasadSpecialty = "ଘୋଳଦହି, ଭଙ୍ଗ ପଣା, କଦଳୀ ଓ ବେଲପତ୍ର ଭୋଗ"
        ),
        FestivalSeed(
            festivalId = "balasore_zilla_mahotsav",
            titleEn = "Baleswar Zilla Mahotsav & Expo",
            titleOr = "ବାଲେଶ୍ୱର ଜିଲ୍ଲା ମହୋତ୍ସବ ଓ ପ୍ରଦର୍ଶନୀ",
            monthPeriodEn = "Margasira (December)",
            monthPeriodOr = "ମାର୍ଗଶୀର ମାସ (ଡିସେମ୍ବର)",
            odiaTithi = "ମାର୍ଗଶୀର ଶୁକ୍ଳପକ୍ଷ ସପ୍ତାହବ୍ୟାପୀ ମହୋତ୍ସବ",
            venueEn = "Gandhi Smruti Bhawan & ITI Grounds, Baleshwar Town",
            venueOr = "ଗାନ୍ଧୀ ସ୍ମୃତି ଭବନ ଓ ITI ପଡ଼ିଆ, ବାଲେଶ୍ୱର",
            category = "Folk & Fair",
            eventMonth = Calendar.DECEMBER,
            eventDay = 24,
            significanceEn = "7-day district grand fair highlighting Baleshwar's handlooms, Nilagiri Dokra metalcraft, Sabai grass goods, and regional folk theater.",
            significanceOr = "୭ ଦିନ ଧରି ବାଲେଶ୍ୱରର କୃଷି, ସବାଇ ଘାସ ହସ୍ତଶିଳ୍ପ, ନୀଳଗିରି ଡୋକ୍ରା ଓ ନାଟକର ମହାସମାରୋହ।",
            ritualsEn = "Fakir Mohan Literary Colloquium, Pallishree Mela Artisans Bazaar",
            ritualsOr = "ଫକୀର ମୋହନ ସାହିତ୍ୟ ଆସର, ପଲ୍ଲୀଶ୍ରୀ ମେଳା ଓ କୁଟୀର ଶିଳ୍ପ ବିକ୍ରୟ",
            specialTransitEn = "Located inside town; easily accessible from anywhere in Baleshwar.",
            specialTransitOr = "ବାଲେଶ୍ୱର ସହରର କେନ୍ଦ୍ରସ୍ଥଳରେ ଅବସ୍ଥିତ, ଚାଲି ଚାଲି ବା ଟୋଟୋରେ ସୁଗମ୍ୟ।",
            prasadSpecialty = "ପାରମ୍ପରିକ ଛେନାପୋଡ଼, ଉଖୁଡ଼ା ଓ କୋରା"
        ),
        FestivalSeed(
            festivalId = "emami_jagannath_ratha_yatra",
            titleEn = "Emami Jagannath Temple Ratha Yatra",
            titleOr = "ଇମାମି ଜଗନ୍ନାଥ ମନ୍ଦିର ରଥଯାତ୍ରା",
            monthPeriodEn = "Ashadha (July)",
            monthPeriodOr = "ଆଷାଢ଼ ମାସ (ଜୁଲାଇ)",
            odiaTithi = "ଆଷାଢ଼ ଶୁକ୍ଳ ଦ୍ୱିତୀୟା (Ratha Yatra)",
            venueEn = "Emami Jagannath Temple, Remuna Road",
            venueOr = "ଇମାମି ଜଗନ୍ନାଥ ମନ୍ଦିର ପରିସର, ରେମୁଣା ରୋଡ଼",
            category = "Temple Festival",
            eventMonth = Calendar.JULY,
            eventDay = 17,
            significanceEn = "Magnificent chariot pulling festival mirroring Puri Dham rituals at Baleshwar's architectural gem, attracting hundreds of thousands from across the region.",
            significanceOr = "ଶ୍ରୀକ୍ଷେତ୍ର ପୁରୀ ଢାଞ୍ଚାରେ ତିନି ରଥ ଟଣା, ଛେରା ପହଁରା ଓ ଗୁଣ୍ଡିଚା ମନ୍ଦିର ଯାତ୍ରାର ଭବ୍ୟ ଉତ୍ସବ।",
            ritualsEn = "Chera Pahanra, Taladhwaja, Darpadalana & Nandighosha Chariot Pulling",
            ritualsOr = "ପହଣ୍ଡି ବିଜେ, ଛେରା ପହଁରା, ତିନି ରଥ ଟଣା ଓ ବାହୁଡ଼ା ଯାତ୍ରା",
            specialTransitEn = "Designated parking hubs along Remuna bypass with feeder auto rickshaws.",
            specialTransitOr = "NH-16 ରେମୁଣା ବାଇପାସରେ ସ୍ୱତନ୍ତ୍ର ପାର୍କିଂ ଓ ଫିଡର ଟୋଟୋ ସେବା।",
            prasadSpecialty = "ମହାପ୍ରସାଦ, ଅବଢ଼ା ଓ ରଥ ଖଜା"
        ),
        FestivalSeed(
            festivalId = "bhusandeswar_rudrabhisheka",
            titleEn = "Bhusandeswar Maha Rudrabhisheka Mela",
            titleOr = "ଭୂଷଣ୍ଡେଶ୍ୱର ମହାରୁଦ୍ରାଭିଷେକ ମେଳା",
            monthPeriodEn = "Shravana (August)",
            monthPeriodOr = "ଶ୍ରାବଣ ମାସ (ଅଗଷ୍ଟ)",
            odiaTithi = "ଶ୍ରାବଣ ଶୁକ୍ଳ ସୋମବାର (Shravan Mondays)",
            venueEn = "Bhusandeswar Temple, Subarnarekha River Bank, Jaleswar",
            venueOr = "ଭୂଷଣ୍ଡେଶ୍ୱର ଶୈବପୀଠ, ସୁବର୍ଣ୍ଣରେଖା ତଟ, ଜଳେଶ୍ୱର",
            category = "Temple Festival",
            eventMonth = Calendar.AUGUST,
            eventDay = 12,
            significanceEn = "Pilgrims carry sacred river waters on foot to bathe Asia's second-largest monolithic black granite Shiva Lingam (12 ft diameter).",
            significanceOr = "ଏସିଆର ଦ୍ୱିତୀୟ ବୃହତ୍ତମ କଳାମୁଗୁନି ପଥର ଶିବଲିଙ୍ଗରେ ସୁବର୍ଣ୍ଣରେଖା ନଦୀର ପବିତ୍ର ଜଳାଭିଷେକ।",
            ritualsEn = "Bol Bom Kanwariya Procession, Milk & Honey Abhisheka, Maha Arati",
            ritualsOr = "ବୋଲବମ୍ କାଉଡ଼ିଆ ପଦଯାତ୍ରା, କ୍ଷୀର ଓ ମହୁ ଅଭିଷେକ, ଅଖଣ୍ଡ ନାମ ସଂକୀର୍ତ୍ତନ",
            specialTransitEn = "Feeder tempos and buses from Jaleswar Railway Station (18 km).",
            specialTransitOr = "ଜଳେଶ୍ୱର ରେଳ ଷ୍ଟେସନରୁ ସିଧାସଳଖ ଟେମ୍ପୋ ଓ ବସ୍ ଯୋଗାଯୋଗ।",
            prasadSpecialty = "ଗଙ୍ଗାଜଳ, ଶ୍ରୀଫଳ, ପଞ୍ଚାମୃତ ଓ ଲଡୁ ଭୋଗ"
        ),
        FestivalSeed(
            festivalId = "pana_sankranti_odia_nababarsa",
            titleEn = "Pana Sankranti (Maha Vishuba Sankranti & Odia New Year)",
            titleOr = "ମହାବିଷୁବ ପଣା ସଂକ୍ରାନ୍ତି ଓ ଓଡ଼ିଆ ନବବର୍ଷ",
            monthPeriodEn = "Baisakha (April 14)",
            monthPeriodOr = "ବୈଶାଖ ୧ ତାରିଖ (୧୪ ଏପ୍ରିଲ)",
            odiaTithi = "ମହାବିଷୁବ ପଣା ସଂକ୍ରାନ୍ତି • ଓଡ଼ିଆ ନୂଆବର୍ଷ",
            venueEn = "Chandaneswar Temple, Remuna Gopinath & Across Baleshwar District",
            venueOr = "ଚନ୍ଦନେଶ୍ୱର ପୀଠ, ରେମୁଣା ଗୋପୀନାଥ ଓ ସମଗ୍ର ବାଲେଶ୍ୱର ଜିଲ୍ଲା",
            category = "Temple Festival",
            eventMonth = Calendar.APRIL,
            eventDay = 14,
            significanceEn = "Marks the traditional Odia New Year (Maha Vishuba Sankranti). Families across Baleshwar prepare sweet Bela Pana (wood apple, chhena, jaggery, and banana drink), hang sacred Basundhara Theki water pots over Tulsi Chaura, and visit Hanuman and Shiva temples.",
            significanceOr = "ଓଡ଼ିଆ ନବବର୍ଷ ଉପଲକ୍ଷେ ଘରେ ଘରେ ସୁସ୍ୱାଦୁ ବେଲ ପଣା ପ୍ରସ୍ତୁତ ହୁଏ, ତୁଳସୀ ଚଉରା ଉପରେ ବସୁନ୍ଧରା ଠେକି ବନ୍ଧାଯାଏ ଏବଂ ହନୁମାନ ଓ ଶିବ ମନ୍ଦିରରେ ସ୍ୱତନ୍ତ୍ର ପୂଜା ଅନୁଷ୍ଠିତ ହୁଏ।",
            ritualsEn = "Basundhara Theki Jala Dhara over Tulsi Chaura, Bela Pana Distribution, Panjika Reading",
            ritualsOr = "ତୁଳସୀ ଚଉରାରେ ବସୁନ୍ଧରା ଠେକି ସ୍ଥାପନ, ବେଲ ଓ ଛେନା ପଣା ଭୋଗ, ନୂତନ ପଞ୍ଜିକା ପଠନ",
            specialTransitEn = "Special pilgrim buses connecting Baleshwar Town to Chandaneswar, Remuna, and Panchalingeswar.",
            specialTransitOr = "ବାଲେଶ୍ୱର ସହରରୁ ଚନ୍ଦନେଶ୍ୱର, ରେମୁଣା ଓ ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱରକୁ ସ୍ୱତନ୍ତ୍ର ବସ୍ ସେବା।",
            prasadSpecialty = "ବେଲ ପଣା, ଛେନା-କଦଳୀ ପଣା ଓ ଛাতୁଆ ଭୋଗ (Bela Pana & Chhatua)"
        ),
        FestivalSeed(
            festivalId = "bagha_jatin_memorial",
            titleEn = "Bagha Jatin Baleshwar Martyrdom Memorial",
            titleOr = "ବାଘା ଯତୀନ ବଳିଦାନ ସ୍ମୃତି ମେଳା",
            monthPeriodEn = "Bhadrava (September)",
            monthPeriodOr = "ଭାଦ୍ରବ ମାସ (ସେପ୍ଟେମ୍ବର)",
            odiaTithi = "୯ ସେପ୍ଟେମ୍ବର ସହିଦ ଦିବସ",
            venueEn = "Chasakhand Memorial Ground, Khantapada",
            venueOr = "ଚାଷାଖଣ୍ଡ ସ୍ମୃତି ପୀଠ, ଖନ୍ତାପଡ଼ା",
            category = "Heritage & Memorial",
            eventMonth = Calendar.SEPTEMBER,
            eventDay = 9,
            significanceEn = "Annual patriotic commemoration honoring revolutionary freedom fighter Jatindranath Mukherjee (Bagha Jatin) who fought British forces at Chasakhand in 1915.",
            significanceOr = "୧୯୧୫ ମସିହାରେ ବ୍ରିଟିଶ ସେନା ବିରୁଦ୍ଧରେ ପ୍ରାଣବଳି ଦେଇଥିବା ବିପ୍ଳବୀ ବାଘା ଯତୀନଙ୍କ ଅମର ସ୍ମୃତିରେ ବାର୍ଷିକ ସଭା।",
            ritualsEn = "Wreath Laying, Freedom Trail March, Youth Martial Arts Exhibition",
            ritualsOr = "ଶ୍ରଦ୍ଧାଞ୍ଜଳି ଅର୍ପଣ, ସ୍ୱାଧୀନତା ପଦଯାତ୍ରା ଓ ଯୁବ କ୍ରୀଡ଼ା ପ୍ରତିଯୋଗିତା",
            specialTransitEn = "Located right on NH-16 at Khantapada; buses stop directly at Chasakhand gate.",
            specialTransitOr = "NH-16 ଖନ୍ତାପଡ଼ା ଛକ ନିକଟରେ ଅବସ୍ଥିତ, ସମସ୍ତ ବସ୍ ସିଧାସଳଖ ରହଣି କରେ।",
            prasadSpecialty = "ଦେଶାତ୍ମବୋଧକ ସ୍ମୃତି ସଭା, ସେବା ସତ୍କାର ଓ ମିଷ୍ଟାନ୍ନ ବଣ୍ଟନ"
        ),
        FestivalSeed(
            festivalId = "balasore_raja_parba",
            titleEn = "Raja Parba (Mithuna Sankranti Swing Festival)",
            titleOr = "ରଜ ପର୍ବ ଓ ଦୋଳି ଉତ୍ସବ",
            monthPeriodEn = "Jyestha - Ashadha (Mid-June)",
            monthPeriodOr = "ଜ୍ୟେଷ୍ଠ - ଆଷାଢ଼ (ଜୁନ୍ ୧୪-୧୬)",
            odiaTithi = "ପହିଲି ରଜ, ରଜ ସଂକ୍ରାନ୍ତି ଓ ଭୂମି ଦହନ",
            venueEn = "Baleshwar Town, Remuna, Nilagiri & Coastal Villages",
            venueOr = "ବାଲେଶ୍ୱର, ରେମୁଣା, ନୀଳଗିରି ଓ ଜିଲ୍ଲାର ସମସ୍ତ ଗ୍ରାମାଞ୍ଚଳ",
            category = "Harvest & Agro",
            eventMonth = Calendar.JUNE,
            eventDay = 14,
            significanceEn = "Joyous 3-day agrarian festival celebrating womanhood and Mother Earth before the arrival of the monsoon. Gardens and mango groves echo with folk songs on decorated bamboo swings (Raja Doli) while families exchange warm Poda Pitha and sweet Raja Pana.",
            significanceOr = "ଧରିତ୍ରୀ ମାତା ଓ ନାରୀତ୍ୱର ସମ୍ମାନରେ ପାଳିତ ତିନି ଦିନିଆ ଗଣପର୍ବ। ଆମ୍ବ ତୋଟାରେ ବାଉଁଶ ଦୋଳି, ରଜ ଗୀତ, ପୋଡ଼ପିଠା ଓ ମିଠା ରଜ ପାନ ଏହାର ମୁଖ୍ୟ ଆକର୍ଷଣ।",
            ritualsEn = "Pahili Raja, Raja Doli Swinging, Poda Pitha Feasting, Traditional Kabaddi & Ludo",
            ritualsOr = "ପହିଲି ରଜ, ଦୋଳି ଖେଳ, ପୋଡ଼ପିଠା ଓ ଚକୁଳି ଭୋଜି, ବସୁମତୀ ସ୍ନାନ",
            specialTransitEn = "Regular town and village buses; festive markets open across Motiganj, Remuna & Soro.",
            specialTransitOr = "ମୋତିଗଞ୍ଜ, ରେମୁଣା ଓ ସୋର ବଜାରରେ ସ୍ୱତନ୍ତ୍ର ରଜ ପାନ ଓ ପିଠା ବଜାର।",
            prasadSpecialty = "ପୋଡ଼ପିଠା, ମଣ୍ଡା, ଆରିସା, କାକରା ଓ ମିଠା ରଜ ପାନ (Poda Pitha & Sweet Raja Pana)"
        ),
        FestivalSeed(
            festivalId = "balasore_durga_puja",
            titleEn = "Baleshwar Sharadiya Durga Puja & Ravan Podi",
            titleOr = "ବାଲେଶ୍ୱର ଶାରଦୀୟ ଦୁର୍ଗା ପୂଜା ଓ ରାବଣ ପୋଡ଼ି",
            monthPeriodEn = "Ashwina (October)",
            monthPeriodOr = "ଆଶ୍ୱିନ ମାସ (ଅକ୍ଟୋବର)",
            odiaTithi = "ଆଶ୍ୱିନ ଶୁକ୍ଳ ଷଷ୍ଠୀ ରୁ ବିଜୟାଦଶମୀ (Maha Saptami to Dashami)",
            venueEn = "Motiganj, Cinema Chhak, Fandi Chhak, Sahadevkhunta & Police Line",
            venueOr = "ମୋତିଗଞ୍ଜ, ସିନେମା ଛକ, ଫାନ୍ଦି ଛକ, ସହଦେବଖୁଣ୍ଟା ଓ ପୋଲିସ ଲାଇନ୍ ପଡ଼ିଆ",
            category = "Temple Festival",
            eventMonth = Calendar.OCTOBER,
            eventDay = 20,
            significanceEn = "Baleshwar's grandest autumn festival transforming the town with artistic silver-and-floral puja pandals, classical Dhak beats, Sandhi Puja lamp lighting, massive Vijayadashami Ravan Podi fireworks, and the majestic Bhasani immersion carnival.",
            significanceOr = "ବାଲେଶ୍ୱର ସହରର ସବୁଠାରୁ ବଡ଼ ଶାରଦୀୟ ପର୍ବ। ଆକର୍ଷଣୀୟ ତୋରଣ, ଢାକ୍ ବାଦ୍ୟ, ସନ୍ଧି ପୂଜା, ରାବଣ ପୋଡ଼ି ଓ ଭବ୍ୟ ଭସାଣି ଶୋଭାଯାତ୍ରା।",
            ritualsEn = "Maha Saptami Nabapatrika, Ashtami Pushpanjali, Sandhi Puja, Sindoor Khela & Bhasani",
            ritualsOr = "ନବପତ୍ରିକା ସ୍ନାନ, ଅଷ୍ଟମୀ ପୁଷ୍ପାଞ୍ଜଳି, ସନ୍ଧି ପୂଜା, ସିନ୍ଦୂର ଖେଳ ଓ ଭସାଣି ଯାତ୍ରା",
            specialTransitEn = "One-way festive pedestrian corridors in Motiganj & Fandi Chhak; late-night town e-rickshaws active.",
            specialTransitOr = "ପୂଜା ସମୟରେ ସହରରେ ସ୍ୱତନ୍ତ୍ର ଟ୍ରାଫିକ୍ ବ୍ୟବସ୍ଥା ଓ ରାତି ପର୍ଯ୍ୟନ୍ତ ଟୋଟୋ ସେବା।",
            prasadSpecialty = "ଖେଚୁଡ଼ି ଭୋଗ, ଡାଲମା, ଖଟା, କ୍ଷୀରି ଓ ମିଷ୍ଟାନ୍ନ"
        ),
        FestivalSeed(
            festivalId = "remuna_dola_purnima",
            titleEn = "Remuna Dola Purnima & Melana Utsav",
            titleOr = "ରେମୁଣା ଦୋଳ ପୂର୍ଣ୍ଣିମା ଓ ମେଳଣ ଉତ୍ସବ",
            monthPeriodEn = "Phalguna (March)",
            monthPeriodOr = "ଫାଲ୍ଗୁନ ମାସ (ମାର୍ଚ୍ଚ)",
            odiaTithi = "ଫାଲ୍ଗୁନ ଶୁକ୍ଳ ପୂର୍ଣ୍ଣିମା (Dola Purnima / Holi)",
            venueEn = "Khirachora Gopinatha Temple, Remuna & Baleshwar Melana Grounds",
            venueOr = "ଶ୍ରୀ କ୍ଷୀରଚୋରା ଗୋପୀନାଥ ମନ୍ଦିର, ରେମୁଣା ଓ ଗ୍ରାମ୍ୟ ମେଳଣ ପଡ଼ିଆ",
            category = "Temple Festival",
            eventMonth = Calendar.MARCH,
            eventDay = 14,
            significanceEn = "Spring color festival centered at Remuna's Khirachora Gopinatha Temple where decorated wooden Vimanas carrying Radha-Krishna idols converge from neighboring villages for rhythmic Sankirtan, Abira offerings, and Amruta Keli Khira distribution.",
            significanceOr = "ବସନ୍ତ ଋତୁର ରଙ୍ଗୀନ ଉତ୍ସବ। ରେମୁଣା କ୍ଷୀରଚୋରା ଗୋପୀନାଥ ମନ୍ଦିର ଓ ଆଖପାଖ ଗ୍ରାମରୁ ସୁସଜ୍ଜିତ ବିମାନ ଆସି ମେଳଣ ପଡ଼ିଆରେ ମିଳିତ ହୁଅନ୍ତି।",
            ritualsEn = "Dola Vimana Procession, Phagu & Abira Offering, Reading of New Panjika, Sankirtan",
            ritualsOr = "ଦୋଳ ବିମାନ ଶୋଭାଯାତ୍ରା, ଫଗୁ-ଅବିର ଖେଳ, ନୂତନ ପଞ୍ଜିକା ଶ୍ରବଣ ଓ ସଂକୀର୍ତ୍ତନ",
            specialTransitEn = "Frequent autos and mini-buses from Baleshwar Town and Remuna Golei throughout Dola week.",
            specialTransitOr = "ବାଲେଶ୍ୱର ଓ ରେମୁଣା ଗୋଲେଇରୁ ପ୍ରତି ୧୦ ମିନିଟରେ ବସ୍ ଓ ଅଟୋ।",
            prasadSpecialty = "ଅମୃତ କେଳି କ୍ଷୀରି, ଖଇ-କୋରା, ଚୁଡ଼ା ଘଷା ଓ ଥଣ୍ଡାଇ"
        ),
        FestivalSeed(
            festivalId = "balasore_kali_puja",
            titleEn = "Baleshwar Deepavali & Shyamasundar Kali Puja",
            titleOr = "ବାଲେଶ୍ୱର ଦୀପାବଳି ଓ କାଳୀ ପୂଜା",
            monthPeriodEn = "Kartika (October - November)",
            monthPeriodOr = "କାର୍ତ୍ତିକ ଅମାବାସ୍ୟା (ଅକ୍ଟୋବର - ନଭେମ୍ବର)",
            odiaTithi = "କାର୍ତ୍ତିକ କୃଷ୍ଣ ଅମାବାସ୍ୟା (Deepavali & Shyama Puja)",
            venueEn = "Sahadevkhunta, Motiganj, Remuna, Soro & Jaleswar",
            venueOr = "ସହଦେବଖୁଣ୍ଟା, ମୋତିଗଞ୍ଜ, ରେମୁଣା, ସୋର ଓ ଜଳେଶ୍ୱର",
            category = "Temple Festival",
            eventMonth = Calendar.NOVEMBER,
            eventDay = 1,
            significanceEn = "Baleshwar glows with thousands of earthen lamps and grand illuminated Kali Puja pandals. Families perform the poignant Odia ritual of 'Bada Badua Daka' with burning jute sticks (Kaunria Kathi) invoking ancestral blessings, followed by midnight Shyama Kali worship.",
            significanceOr = "ଆଲୋକର ପର୍ବ ଦୀପାବଳିରେ ଘରେ ଘରେ କାଉଁରିଆ କାଠି ଜାଳି 'ବଡ଼ ବଡ଼ୁଆ ଡାକ' ପାଳନ ସହ ସହରରେ ଭବ୍ୟ ମା' ଶ୍ୟାମାକାଳୀ ପୂଜା ଓ ମେଳା ଅନୁଷ୍ଠିତ ହୁଏ।",
            ritualsEn = "Bada Badua Daka (Kaunria Kathi), Earthen Diya Lighting, Midnight Kali Puja & Pushpanjali",
            ritualsOr = "ବଡ଼ ବଡ଼ୁଆ ଡାକ, କାଉଁରିଆ କାଠି ପ୍ରଜ୍ଜ୍ୱଳନ, ଦୀପଦାନ ଓ ମଧ୍ୟରାତ୍ରି କାଳୀ ପୂଜା",
            specialTransitEn = "Town shuttle autos and evening lighting corridors active across Sahadevkhunta and Station Square.",
            specialTransitOr = "ସହଦେବଖୁଣ୍ଟା ଓ ଷ୍ଟେସନ ଛକରେ ସନ୍ଧ୍ୟା ସ୍ୱତନ୍ତ୍ର ଆଲୋକମାଳା ଓ ଯାତାୟାତ।",
            prasadSpecialty = "ଖେଚୁଡ଼ି, ପାୟସ, ପୁରୀ-ଡାଲମା ଓ ମାଳପୁଆ"
        ),
        FestivalSeed(
            festivalId = "nilagiri_ratha_yatra",
            titleEn = "Nilagiri Royal Ratha Yatra & Bahuda Utsav",
            titleOr = "ନୀଳଗିରି ରାଜକୀୟ ରଥଯାତ୍ରା ଓ ବାହୁଡ଼ା ଉତ୍ସବ",
            monthPeriodEn = "Ashadha (June - July)",
            monthPeriodOr = "ଆଷାଢ଼ ମାସ (ଜୁନ୍ - ଜୁଲାଇ)",
            odiaTithi = "ଆଷାଢ଼ ଶୁକ୍ଳ ଦ୍ୱିତୀୟା (Ratha Yatra)",
            venueEn = "Nilagiri Sri Jagannath Temple & Rajbati Bada Danda",
            venueOr = "ନୀଳଗିରି ଶ୍ରୀ ଜଗନ୍ନାଥ ମନ୍ଦିର ଓ ରାଜବାଟୀ ବଡ଼ଦାଣ୍ଡ",
            category = "Temple Festival",
            eventMonth = Calendar.JULY,
            eventDay = 7,
            significanceEn = "Historic centuries-old chariot festival of the former Nilagiri Princely State where devotees from Nilagiri, Kuldiha hills, and Baleshwar gather along the royal Bada Danda to pull the grand wooden chariot amidst traditional tribal Madala drums and Ghanta-Kartala.",
            significanceOr = "ନୀଳଗିରି ରାଜବାଟୀ ବଡ଼ଦାଣ୍ଡରେ ଶତାଦ୍ଦୀ ପୁରାତନ ପରମ୍ପରା ଅନୁଯାୟୀ ପ୍ରଭୁ ଜଗନ୍ନାଥଙ୍କ ଭବ୍ୟ ରଥଯାତ୍ରା, ଛେରା ପହଁରା ଓ ବାହୁଡ଼ା ଯାତ୍ରା।",
            ritualsEn = "Pahandi Bije, Royal Chhera Pahanra, Grand Chariot Pulling, Hera Panchami & Bahuda",
            ritualsOr = "ପହଣ୍ଡି ବିଜେ, ଛେରା ପହଁରା, ରଥ ଟଣା, ହେରା ପଞ୍ଚମୀ ଓ ବାହୁଡ଼ା ଯାତ୍ରା",
            specialTransitEn = "Special OSRTC & private buses every 15 minutes from Baleshwar Sahadevkhunta to Nilagiri.",
            specialTransitOr = "ସହଦେବଖୁଣ୍ଟା ବସ୍ ଷ୍ଟାଣ୍ଡରୁ ନୀଳଗିରି ପ୍ରତି ୧୫ ମିନିଟରେ ସ୍ୱତନ୍ତ୍ର ବସ୍।",
            prasadSpecialty = "ମହାପ୍ରସାଦ ଅନ୍ନ, ପୋଡ଼ପିଠା ଓ ରଥ ଖଜା"
        ),
        FestivalSeed(
            festivalId = "langaleswar_jagar_mela",
            titleEn = "Langaleswar & Maninageswar Maha Shivaratri Jagar Mela",
            titleOr = "ଲାଙ୍ଗଳେଶ୍ୱର ଓ ମଣିନାଗେଶ୍ୱର ଜାଗର ମେଳା",
            monthPeriodEn = "Phalguna (February - March)",
            monthPeriodOr = "ଫାଲ୍ଗୁନ ମାସ (ଫେବୃଆରୀ - ମାର୍ଚ୍ଚ)",
            odiaTithi = "ଫାଲ୍ଗୁନ କୃଷ୍ଣ ଚତୁର୍ଦ୍ଦଶୀ (Maha Shivaratri)",
            venueEn = "Langaleswar Temple (Baliapal) & Maninageswar Temple (Bardhanpur)",
            venueOr = "ଲାଙ୍ଗଳେଶ୍ୱର ପୀଠ (ବାଲିଆପାଳ) ଓ ମଣିନାଗେଶ୍ୱର ପୀଠ (ବର୍ଦ୍ଧନପୁର)",
            category = "Folk & Fair",
            eventMonth = Calendar.FEBRUARY,
            eventDay = 26,
            significanceEn = "Iconic rural Shaivite Jagar fairs drawing tens of thousands of devotees for midnight Mahadeepa elevation, traditional Odia Pala, Daskathia storytelling, and rustic rural craft bazaars across Baliapal and Bardhanpur.",
            significanceOr = "ବାଲିଆପାଳର ଲାଙ୍ଗଳେଶ୍ୱର ଓ ବର୍ଦ୍ଧନପୁରର ମଣିନାଗେଶ୍ୱର ପୀଠରେ ରାତ୍ରି ଉଜାଗର, ମହାଦୀପ ଦର୍ଶନ, ପାଲା ଓ ଦାସକାଠିଆ ମହୋତ୍ସବ।",
            ritualsEn = "Chariprahara Rudrabhisheka, Akhanda Deepa Vigil, Midnight Mahadeepa & Folk Pala",
            ritualsOr = "ଚାରିପ୍ରହର ରୁଦ୍ରାଭିଷେକ, ଅଖଣ୍ଡ ଦୀପ ଜାଗର, ମହାଦୀପ ଉଠାଣ ଓ ପାଲା",
            specialTransitEn = "Extra night buses along Baleshwar–Baliapal and NH-16 Bardhanpur routes.",
            specialTransitOr = "ବାଲେଶ୍ୱର-ବାଲିଆପାଳ ଓ NH-16 ବର୍ଦ୍ଧନପୁର ରୁଟରେ ସ୍ୱତନ୍ତ୍ର ରାତ୍ରି ବସ୍।",
            prasadSpecialty = "ଘୋଳଦହି ପଣା, ବେଲପତ୍ର, କଦଳୀ ଓ ଚୁଡ଼ା-ଗୁଡ଼ ଭୋଗ"
        ),
        FestivalSeed(
            festivalId = "sajanagarh_chandi_yatra",
            titleEn = "Sajanagarh Maa Bhudhar Chandi Chaitra Parba",
            titleOr = "ସଜନାଗଡ଼ ମା' ଭୂଧର ଚଣ୍ଡୀ ଚୈତ୍ର ପର୍ବ",
            monthPeriodEn = "Chaitra (April)",
            monthPeriodOr = "ଚୈତ୍ର ମାସ (ଏପ୍ରିଲ)",
            odiaTithi = "ଚୈତ୍ର ଶୁକ୍ଳ ଅଷ୍ଟମୀ ଓ ମହାବିଷୁବ ସଂକ୍ରାନ୍ତି",
            venueEn = "Maa Bhudhar Chandi Shakti Peetha, Sajanagarh, Nilagiri",
            venueOr = "ମା' ଭୂଧର ଚଣ୍ଡୀ ଶକ୍ତିପୀଠ, ସଜନାଗଡ଼, ନୀଳଗିରି",
            category = "Folk & Fair",
            eventMonth = Calendar.APRIL,
            eventDay = 12,
            significanceEn = "Vibrant spring Shakti festival at the foothill temple of Maa Bhudhar Chandi featuring sacred Ghata Yatra processions, traditional Nilagiri Chhau dance recitals, and hill-community fairs.",
            significanceOr = "ସଜନାଗଡ଼ ମା' ଭୂଧର ଚଣ୍ଡୀ ପୀଠରେ ପାରମ୍ପରିକ ଘଟ ଯାତ୍ରା, ଚୈତ୍ର ପୂଜା ଓ ନୀଳଗିରି ଛଉ ନୃତ୍ୟ ସମାରୋହ।",
            ritualsEn = "Sacred Ghata Yatra, Chandi Patha Recitation, Chhau Folk Dance & Community Fair",
            ritualsOr = "ପବିତ୍ର ଘଟ ଯାତ୍ରା, ଚଣ୍ଡୀ ପାଠ, ଛଉ ନୃତ୍ୟ ପ୍ରଦର୍ଶନ ଓ ଗ୍ରାମ୍ୟ ମେଳା",
            specialTransitEn = "Nilagiri route buses and shared autos from Nilagiri Town (4 km to Sajanagarh).",
            specialTransitOr = "ନୀଳଗିରି ସହରରୁ ସଜନାଗଡ଼ (୪ କି.ମି) ପାଇଁ ନିୟମିତ ଅଟୋ ଓ ବସ୍।",
            prasadSpecialty = "ଖେଚୁଡ଼ି, ପାୟସ, ପଣା ଓ ପାରମ୍ପରିକ ମିଷ୍ଟାନ୍ନ"
        ),
        FestivalSeed(
            festivalId = "balasore_gajalaxmi_puja",
            titleEn = "Baleshwar Gajalaxmi Puja & Kumara Purnima Fair",
            titleOr = "ବାଲେଶ୍ୱର ଗଜଲକ୍ଷ୍ମୀ ପୂଜା ଓ କୁମାର ପୂର୍ଣ୍ଣିମା ମେଳା",
            monthPeriodEn = "Ashwina (October)",
            monthPeriodOr = "ଆଶ୍ୱିନ ପୂର୍ଣ୍ଣିମା (ଅକ୍ଟୋବର)",
            odiaTithi = "ଆଶ୍ୱିନ ଶୁକ୍ଳ ପୂର୍ଣ୍ଣିମା (Kumara Purnima)",
            venueEn = "Station Square, Motiganj, Soro & Jaleswar Trade Grounds",
            venueOr = "ଷ୍ଟେସନ ଛକ, ମୋତିଗଞ୍ଜ, ସୋର ଓ ଜଳେଶ୍ୱର ପଡ଼ିଆ",
            category = "Folk & Fair",
            eventMonth = Calendar.OCTOBER,
            eventDay = 25,
            significanceEn = "Week-long autumn celebration honoring Goddess Gajalaxmi with illuminated pandals, young women celebrating Kumara Purnima with 'Jahni Osha' and 'Chanda Chakata' moonrise offerings, and bustling regional fairs.",
            significanceOr = "କୁମାର ପୂର୍ଣ୍ଣିମା ଅବସରରେ ସହର ଓ ସୋର-ଜଳେଶ୍ୱରରେ ଭବ୍ୟ ମା' ଗଜଲକ୍ଷ୍ମୀ ପୂଜା, ଜହ୍ନି ଓଷା, ଚାନ୍ଦ ଚକଟା ଭୋଗ ଓ ସପ୍ତାହବ୍ୟାପୀ ମେଳା।",
            ritualsEn = "Kumara Purnima Moonrise Puja, Chanda Chakata Offering, Gajalaxmi Alati & Autumn Fair",
            ritualsOr = "କୁମାର ପୂର୍ଣ୍ଣିମା ଜହ୍ନ ପୂଜା, ଚାନ୍ଦ ଚକଟା ଭୋଗ, ଗଜଲକ୍ଷ୍ମୀ ଆଳତି ଓ ମେଳା",
            specialTransitEn = "Located right around Baleshwar Railway Station & Motiganj; walkable & e-rickshaw accessible.",
            specialTransitOr = "ବାଲେଶ୍ୱର ଷ୍ଟେସନ ଛକ ଓ ମୋତିଗଞ୍ଜ ଅଞ୍ଚଳରେ ସହଜ ଯାତାୟାତ।",
            prasadSpecialty = "ଖଇ, ନଡ଼ିଆ, କଦଳୀ, ଛେନା ଚାନ୍ଦ ଚକଟା ଓ ଖିରି"
        )
    )

    /**
     * Initializes base festival records in Room database if table is empty,
     * inserts any newly added seed festivals, and updates remaining days based on current system time.
     */
    suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
        val existing = dao.getAllFestivalsSync()
        val existingIds = existing.map { it.festivalId }.toSet()
        val now = Calendar.getInstance()

        val missingSeeds = festivalSeeds.filter { it.festivalId !in existingIds }
        if (missingSeeds.isNotEmpty()) {
            val entities = missingSeeds.map { seed ->
                val daysRemaining = calculateDaysRemaining(seed.eventMonth, seed.eventDay, now)
                val eventDateStr = "${seed.eventDay} ${getMonthName(seed.eventMonth)} ${now.get(Calendar.YEAR)}"
                OdiaFestivalEntity(
                    festivalId = seed.festivalId,
                    titleEn = seed.titleEn,
                    titleOr = seed.titleOr,
                    monthPeriodEn = seed.monthPeriodEn,
                    monthPeriodOr = seed.monthPeriodOr,
                    odiaTithi = seed.odiaTithi,
                    venueEn = seed.venueEn,
                    venueOr = seed.venueOr,
                    category = seed.category,
                    eventDate = eventDateStr,
                    daysRemaining = daysRemaining,
                    significanceEn = seed.significanceEn,
                    significanceOr = seed.significanceOr,
                    ritualsEn = seed.ritualsEn,
                    ritualsOr = seed.ritualsOr,
                    specialTransitEn = seed.specialTransitEn,
                    specialTransitOr = seed.specialTransitOr,
                    prasadSpecialty = seed.prasadSpecialty,
                    isStarred = seed.festivalId in listOf(
                        "chandipur_beach_festival",
                        "pana_sankranti_odia_nababarsa",
                        "chandaneswar_chadak",
                        "balaramgadi_boita_bandana",
                        "remuna_khirachora_chandan"
                    ),
                    lastUpdatedTimestamp = System.currentTimeMillis()
                )
            }
            dao.insertFestivals(entities)
        }

        for (item in existing) {
            val seed = festivalSeeds.find { it.festivalId == item.festivalId }
            if (seed != null) {
                val updatedDays = calculateDaysRemaining(seed.eventMonth, seed.eventDay, now)
                dao.updateDaysRemaining(item.festivalId, updatedDays, System.currentTimeMillis())
            }
        }
    }

    /**
     * Re-calculates countdown days and simulates live cultural festival telemetry refresh.
     */
    suspend fun refreshFestivalDates(): Result<Unit> = withContext(Dispatchers.IO) {
        _isRefreshing.value = true
        try {
            ensureInitialized()
            val existing = dao.getAllFestivalsSync()
            val now = Calendar.getInstance()

            for (item in existing) {
                val seed = festivalSeeds.find { it.festivalId == item.festivalId }
                if (seed != null) {
                    val updatedDays = calculateDaysRemaining(seed.eventMonth, seed.eventDay, now)
                    dao.updateDaysRemaining(item.festivalId, updatedDays, System.currentTimeMillis())
                }
            }

            _lastSyncTime.value = getFormattedTime()
            _autoUpdateCycle.value += 1
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            _isRefreshing.value = false
        }
    }

    /**
     * Toggles favorite status in Room Database.
     */
    suspend fun toggleStar(id: Long, currentStarred: Boolean) = withContext(Dispatchers.IO) {
        dao.toggleStar(id, !currentStarred)
    }

    /**
     * Allows event organizers to manually input and persist a new local Balasore event,
     * festival, or significant date into the Room calendar database.
     */
    suspend fun addOrganizerEvent(
        title: String,
        organizerName: String,
        eventDate: String,
        eventTime: String,
        venue: String,
        category: String,
        description: String,
        daysRemaining: Int = 5
    ): OdiaFestivalEntity = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim().ifBlank { "Balasore Community Cultural Event" }
        val cleanOrganizer = organizerName.trim().ifBlank { "Balasore Event Organizer Committee" }
        val cleanVenue = venue.trim().ifBlank { "Gandhi Smruti Bhawan, Balasore Town" }
        val cleanDate = eventDate.trim().ifBlank { "24 Dec 2026" }
        val cleanTime = eventTime.trim().ifBlank { "05:00 PM – 09:00 PM IST" }
        val cleanDesc = description.trim().ifBlank {
            "Organized by $cleanOrganizer at $cleanVenue ($cleanTime). Open to all Balasore citizens and visitors."
        }
        val entity = OdiaFestivalEntity(
            festivalId = "org_evt_${System.currentTimeMillis()}",
            titleEn = cleanTitle,
            titleOr = cleanTitle,
            monthPeriodEn = cleanDate,
            monthPeriodOr = cleanDate,
            odiaTithi = cleanTime,
            venueEn = "$cleanVenue • Organizer: $cleanOrganizer",
            venueOr = "$cleanVenue • ଆୟୋଜକ: $cleanOrganizer",
            category = category.ifBlank { "Folk & Fair" },
            eventDate = cleanDate,
            daysRemaining = daysRemaining.coerceAtLeast(1),
            significanceEn = cleanDesc,
            significanceOr = cleanDesc,
            ritualsEn = "Organizer: $cleanOrganizer • Schedule: $cleanTime",
            ritualsOr = "ଆୟୋଜକ: $cleanOrganizer • ସମୟ: $cleanTime",
            specialTransitEn = "City Bus & Auto Shuttle Available",
            specialTransitOr = "ସିଟି ବସ୍ ଉପଲବ୍ଧ",
            prasadSpecialty = "Community Refreshments & Cultural Showcase",
            isStarred = true,
            lastUpdatedTimestamp = System.currentTimeMillis()
        )
        val generatedId = dao.insertFestival(entity)
        _lastSyncTime.value = getFormattedTime()
        entity.copy(id = generatedId)
    }

    private fun calculateDaysRemaining(targetMonth: Int, targetDay: Int, now: Calendar): Int {
        val target = Calendar.getInstance().apply {
            set(Calendar.MONTH, targetMonth)
            set(Calendar.DAY_OF_MONTH, targetDay)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (target.before(now)) {
            // If passed this year, roll forward to next year
            target.add(Calendar.YEAR, 1)
        }

        val diffMillis = target.timeInMillis - now.timeInMillis
        return (diffMillis / (1000 * 60 * 60 * 24)).toInt().coerceAtLeast(0)
    }

    private fun getMonthName(monthIndex: Int): String {
        val months = arrayOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
        return months.getOrElse(monthIndex) { "" }
    }

    private fun getFormattedTime(): String {
        val sdf = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
        return sdf.format(Date())
    }

    companion object {
        @Volatile
        private var INSTANCE: OdiaFestivalRepository? = null

        fun getInstance(context: Context): OdiaFestivalRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: OdiaFestivalRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
