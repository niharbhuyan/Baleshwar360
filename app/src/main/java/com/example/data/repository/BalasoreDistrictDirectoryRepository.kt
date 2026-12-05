package com.example.data.repository

import com.example.data.model.AppLanguage

enum class DirectoryEntityCategory(
    val id: String,
    val labelEn: String,
    val labelOd: String,
    val emoji: String
) {
    SCHOOLS("SCHOOLS", "Schools", "ବିଦ୍ୟାଳୟ", "🏫"),
    COLLEGES_UNIVERSITIES("COLLEGES_UNIVERSITIES", "Colleges & Univ", "କଲେଜ ଓ ବିଶ୍ୱବିଦ୍ୟାଳୟ", "🎓"),
    ENGINEERING("ENGINEERING", "Engineering", "ଇଞ୍ଜିନିୟରିଂ", "⚙️"),
    MEDICAL_COLLEGES("MEDICAL_COLLEGES", "Medical Colleges", "ମେଡିକାଲ କଲେଜ", "🩺"),
    ANGANWADI("ANGANWADI", "Anganwadi ICDS", "ଅଙ୍ଗନବାଡ଼ି", "👶"),
    TEMPLES("TEMPLES", "Temples", "ମନ୍ଦିର", "🛕"),
    HOSPITALS("HOSPITALS", "Hospitals", "ହସ୍ପିଟାଲ", "🏥"),
    CLINICS("CLINICS", "Clinics", "କ୍ଲିନିକ୍", "🩺"),
    PATHOLOGY("PATHOLOGY", "Pathology", "ପାଥୋଲୋଜି", "🔬"),
    PHARMACY_MEDICINES("PHARMACY_MEDICINES", "Chemists & Medicines", "ଔଷଧ ଓ କେମିଷ୍ଟ", "💊"),
    SHOPPING_GROCERIES_ELECTRONICS("SHOPPING_GROCERIES_ELECTRONICS", "Kirana, Malls & Electronics", "ବଜାର, କିରାଣା ଓ ଇଲେକ୍ଟ୍ରୋନିକ୍ସ", "🛍️"),
    GOVT_OFFICES("GOVT_OFFICES", "Govt Offices & Officials", "ସରକାରୀ କାର୍ଯ୍ୟାଳୟ", "🏛️"),
    RESTAURANTS_STREET_FOOD("RESTAURANTS_STREET_FOOD", "Restaurants & Street Food", "ରେଷ୍ଟୁରାଣ୍ଟ ଓ ଷ୍ଟ୍ରିଟ୍ ଫୁଡ୍", "🍽️"),
    HOTELS_LODGES_RESORTS("HOTELS_LODGES_RESORTS", "Hotels, Resorts & Lodges", "ହୋଟେଲ୍, ରିସୋର୍ଟ ଓ ଲଜ୍", "🏨");

    fun label(language: AppLanguage): String =
        if (language == AppLanguage.ODIA) labelOd else labelEn
}

data class DistrictDirectoryEntry(
    val id: String,
    val name: String,
    val odiaName: String,
    val category: DirectoryEntityCategory,
    val subType: String,
    val blockOrArea: String,
    val address: String,
    val pinCode: String,
    val timingsOrHours: String,
    val affiliationOrAuthority: String,
    val programsOrServices: List<String>,
    val highlights: String,
    val phone: String? = null,
    val websiteUrl: String? = null,
    val latitude: Double = 21.4934,
    val longitude: Double = 86.9325
)

/**
 * Unified Baleshwar (Balasore) District Directory covering:
 * Schools, Degree Colleges, Universities, Engineering Schools & Colleges,
 * Medical / Nursing / Pharmacy Colleges, Anganwadi & ICDS Projects (all blocks),
 * Temples, Hospitals (Govt, AIIMS Satellite, Block CHCs & Private), Clinics & Polyclinics,
 * and NABL / Nidan Pathology & Diagnostic Labs.
 */
object BalasoreDistrictDirectoryRepository {

    val schoolsList: List<DistrictDirectoryEntry> = listOf(
        DistrictDirectoryEntry(
            id = "sch_zilla_school",
            name = "Balasore Zilla School",
            odiaName = "ବାଲେଶ୍ୱର ଜିଲ୍ଲା ସ୍କୁଲ",
            category = DirectoryEntityCategory.SCHOOLS,
            subType = "Historic Govt High School (BSE Odisha)",
            blockOrArea = "Balasore Town",
            address = "Zilla School Chhak, Kacheri Road, Balasore",
            pinCode = "756001",
            timingsOrHours = "10:00 AM - 04:00 PM (Mon-Sat)",
            affiliationOrAuthority = "Board of Secondary Education (BSE), Odisha • Est. 1853",
            programsOrServices = listOf("Class VI - X Odia & English Medium", "Science & Computer Labs", "NCC & Scouts", "Heritage Library"),
            highlights = "One of Odisha's oldest historic government high schools with notable literary and freedom-movement alumni.",
            phone = "06782-262140",
            latitude = 21.4938,
            longitude = 86.9235
        ),
        DistrictDirectoryEntry(
            id = "sch_kv_1",
            name = "Kendriya Vidyalaya No. 1, Balasore",
            odiaName = "କେନ୍ଦ୍ରୀୟ ବିଦ୍ୟାଳୟ ନଂ-୧, ବାଲେଶ୍ୱର",
            category = DirectoryEntityCategory.SCHOOLS,
            subType = "Central Govt Senior Secondary School (CBSE)",
            blockOrArea = "Balasore Town",
            address = "Professor Colony, Indira Gandhi Marg, Balasore",
            pinCode = "756001",
            timingsOrHours = "07:30 AM - 01:40 PM (Mon-Sat)",
            affiliationOrAuthority = "Kendriya Vidyalaya Sangathan • CBSE New Delhi",
            programsOrServices = listOf("Class I - XII (Science & Commerce)", "Atal Tinkering Lab", "Smart Classrooms", "Defense & Central Quota"),
            highlights = "Premier central government CBSE school serving defense (PXE/ITR Chandipur) and civil employee families.",
            phone = "06782-262371",
            websiteUrl = "https://no1balasore.kvs.ac.in",
            latitude = 21.4888,
            longitude = 86.9355
        ),
        DistrictDirectoryEntry(
            id = "sch_kv_2",
            name = "Kendriya Vidyalaya No. 2, Balasore (Januganj)",
            odiaName = "କେନ୍ଦ୍ରୀୟ ବିଦ୍ୟାଳୟ ନଂ-୨, ଜନୁଗଞ୍ଜ (ରେମୁଣା)",
            category = DirectoryEntityCategory.SCHOOLS,
            subType = "Central Govt School (CBSE)",
            blockOrArea = "Remuna",
            address = "Januganj / Near Remuna Golei, Balasore",
            pinCode = "756019",
            timingsOrHours = "07:30 AM - 01:40 PM (Mon-Sat)",
            affiliationOrAuthority = "Kendriya Vidyalaya Sangathan • CBSE New Delhi",
            programsOrServices = listOf("Class I - XII", "STEM & Robotics Lab", "Sports Ground", "Computer Literacy"),
            highlights = "Second Kendriya Vidyalaya campus serving the Remuna, Januganj, and Balgopalpur industrial belt.",
            phone = "06782-275120",
            websiteUrl = "https://no2balasore.kvs.ac.in",
            latitude = 21.5150,
            longitude = 86.9010
        ),
        DistrictDirectoryEntry(
            id = "sch_jnv_bagudi",
            name = "Jawahar Navodaya Vidyalaya (JNV), Bagudi",
            odiaName = "ଜବାହର ନବୋଦୟ ବିଦ୍ୟାଳୟ, ବାଗୁଡ଼ି",
            category = DirectoryEntityCategory.SCHOOLS,
            subType = "Residential Central Govt School (CBSE)",
            blockOrArea = "Soro / Bahanaga",
            address = "At-Bagudi (Mahumuhan), Dist-Balasore",
            pinCode = "756045",
            timingsOrHours = "24x7 Residential Campus (School 07:45 AM - 01:45 PM)",
            affiliationOrAuthority = "Navodaya Vidyalaya Samiti • Ministry of Education, Govt of India",
            programsOrServices = listOf("Class VI - XII Free Residential", "JNVST Entrance Admission", "Science Laboratories", "Hostel & Mess"),
            highlights = "Fully residential co-educational CBSE institution providing free quality education to rural merit scholars.",
            phone = "06788-221540",
            websiteUrl = "https://navodaya.gov.in",
            latitude = 21.3185,
            longitude = 86.7160
        ),
        DistrictDirectoryEntry(
            id = "sch_dav_balasore",
            name = "DAV Public School, Balasore",
            odiaName = "ଡି.ଏ.ଭି. ପବ୍ଲିକ୍ ସ୍କୁଲ, ବାଲେଶ୍ୱର",
            category = DirectoryEntityCategory.SCHOOLS,
            subType = "Private Co-Ed Senior Secondary (CBSE)",
            blockOrArea = "Balasore Town",
            address = "Sovarampur / Balia Road, Balasore",
            pinCode = "756001",
            timingsOrHours = "07:30 AM - 01:50 PM (Mon-Sat)",
            affiliationOrAuthority = "DAV College Managing Committee • CBSE",
            programsOrServices = listOf("Nursery to Class XII (PCM, PCB, Commerce)", "JEE/NEET Foundation", "Vedic & Moral Education", "Bus Fleet"),
            highlights = "Widely recognized CBSE senior secondary school known for science board results and Olympiad prep.",
            phone = "06782-265900",
            websiteUrl = "https://davbls.org",
            latitude = 21.4842,
            longitude = 86.9154
        ),
        DistrictDirectoryEntry(
            id = "sch_st_vincents",
            name = "St. Vincent's Convent School, Balasore",
            odiaName = "ସେଣ୍ଟ ଭିନସେଣ୍ଟସ୍ କନଭେଣ୍ଟ ସ୍କୁଲ",
            category = DirectoryEntityCategory.SCHOOLS,
            subType = "ICSE & ISC Minority School",
            blockOrArea = "Balasore Town",
            address = "Kacheri Road / Manikhamb, Balasore",
            pinCode = "756001",
            timingsOrHours = "07:30 AM - 01:30 PM (Mon-Fri)",
            affiliationOrAuthority = "CISCE New Delhi (ICSE Class X & ISC Class XII) • Est. 1974",
            programsOrServices = listOf("LKG to Class XII (ICSE / ISC)", "Science & Humanities", "Debate & Choir", "Sports Arena"),
            highlights = "Established in 1974 by the Sisters of CMC; one of Balasore's top English-medium ICSE/ISC schools.",
            phone = "06782-262518",
            latitude = 21.4912,
            longitude = 86.9278
        ),
        DistrictDirectoryEntry(
            id = "sch_st_thomas",
            name = "St. Thomas Convent School, Balasore",
            odiaName = "ସେଣ୍ଟ ଥୋମାସ୍ କନଭେଣ୍ଟ ସ୍କୁଲ",
            category = DirectoryEntityCategory.SCHOOLS,
            subType = "ICSE English Medium School",
            blockOrArea = "Balasore Sadar",
            address = "At-Kalidaspur, PO-Haripur / Bhimpura, Balasore",
            pinCode = "756003",
            timingsOrHours = "07:45 AM - 01:45 PM",
            affiliationOrAuthority = "CISCE New Delhi (ICSE)",
            programsOrServices = listOf("Primary to Class X ICSE", "Computer & Science Labs", "School Transport"),
            highlights = "Prominent English-medium school serving southern Balasore town, Bhimpura, and Chandipur Road.",
            phone = "06782-241122",
            websiteUrl = "https://stthomascsbls.org.in",
            latitude = 21.4720,
            longitude = 86.9420
        ),
        DistrictDirectoryEntry(
            id = "sch_modern_public",
            name = "Modern Public School, Kuruda",
            odiaName = "ମଡର୍ଣ୍ଣ ପବ୍ଲିକ୍ ସ୍କୁଲ, କୁରୁଡ଼ା",
            category = DirectoryEntityCategory.SCHOOLS,
            subType = "Private CBSE Senior Secondary School",
            blockOrArea = "Kuruda / Sadar",
            address = "Meghadambaru, PO-Kuruda, Balasore",
            pinCode = "756056",
            timingsOrHours = "07:30 AM - 02:00 PM (Mon-Sat)",
            affiliationOrAuthority = "CBSE New Delhi",
            programsOrServices = listOf("Pre-Primary to Class XII", "Day-Boarding & Hostel", "Science & Computer Labs", "School Buses"),
            highlights = "Large green campus near NH-16 Kuruda offering CBSE curriculum and competitive coaching support.",
            phone = "06782-255344",
            websiteUrl = "https://mpsbalasore.org",
            latitude = 21.4668,
            longitude = 86.8992
        ),
        DistrictDirectoryEntry(
            id = "sch_town_high",
            name = "Town High School, Mallikashpur",
            odiaName = "ଟାଉନ୍ ହାଇସ୍କୁଲ, ମଲ୍ଲିକାଶପୁର",
            category = DirectoryEntityCategory.SCHOOLS,
            subType = "Govt Aided High School (BSE Odisha)",
            blockOrArea = "Balasore Town",
            address = "Pragati Nagar, Mallikashpur (Ward 21), Balasore",
            pinCode = "756001",
            timingsOrHours = "10:00 AM - 04:00 PM (Mon-Sat)",
            affiliationOrAuthority = "Board of Secondary Education (BSE), Odisha",
            programsOrServices = listOf("Class VI - X", "State Merit Scholarships", "Mo School Alumni Initiatives"),
            highlights = "Well-known city high school in Mallikashpur serving central and northern town neighborhoods.",
            phone = "06782-263410",
            latitude = 21.5032,
            longitude = 86.9245
        ),
        DistrictDirectoryEntry(
            id = "sch_oav_remuna",
            name = "Odisha Adarsha Vidyalaya (OAV), Remuna",
            odiaName = "ଓଡ଼ିଶା ଆଦର୍ଶ ବିଦ୍ୟାଳୟ, ରେମୁଣା",
            category = DirectoryEntityCategory.SCHOOLS,
            subType = "State Govt Model English Medium School (CBSE)",
            blockOrArea = "Remuna",
            address = "At-Sutei, PO-Chhanapur, Via-Kuruda, Balasore",
            pinCode = "756056",
            timingsOrHours = "08:30 AM - 02:45 PM (Mon-Sat)",
            affiliationOrAuthority = "Odisha Adarsha Vidyalaya Sangathan (OAVS) • CBSE",
            programsOrServices = listOf("Class VI - XII Free English Medium", "Girls Hostel", "STEM Labs", "OAVET Admission"),
            highlights = "Flagship state-funded CBSE English-medium model school; sister OAV branches run in Khaira, Bhograi, Soro, Jaleswar & Nilagiri.",
            websiteUrl = "https://oav.edu.in",
            latitude = 21.5015,
            longitude = 86.8795
        ),
        DistrictDirectoryEntry(
            id = "sch_ssvm_balia",
            name = "Saraswati Shishu Vidya Mandir, Balia",
            odiaName = "ସରସ୍ୱତୀ ଶିଶୁ ବିଦ୍ୟା ମନ୍ଦିର, ବାଲିଆ",
            category = DirectoryEntityCategory.SCHOOLS,
            subType = "Vidya Bharati / BSE Odisha School",
            blockOrArea = "Balasore Town",
            address = "Balia, Near OT Road / Industrial Area, Balasore",
            pinCode = "756056",
            timingsOrHours = "07:30 AM - 01:30 PM (Mon-Sat)",
            affiliationOrAuthority = "Shiksha Vikas Samiti Odisha • BSE Odisha",
            programsOrServices = listOf("Shishu Vatika to Class X", "Value & Cultural Education", "Science Exhibitions", "Yoga"),
            highlights = "Part of Balasore's widely attended Saraswati Shishu Vidya Mandir network across Balia, Nilagiri, Soro, and Jaleswar.",
            phone = "06782-264180",
            latitude = 21.4820,
            longitude = 86.9125
        )
    )

    val collegesAndUniversitiesList: List<DistrictDirectoryEntry> = listOf(
        DistrictDirectoryEntry(
            id = "univ_fm_university",
            name = "Fakir Mohan University (FM University)",
            odiaName = "ଫକୀର ମୋହନ ବିଶ୍ୱବିଦ୍ୟାଳୟ",
            category = DirectoryEntityCategory.COLLEGES_UNIVERSITIES,
            subType = "State Public University (NAAC Accredited)",
            blockOrArea = "Remuna / Nuapadhi",
            address = "Vyasa Vihar, Nuapadhi, Balasore (Old Campus: Mallikashpur)",
            pinCode = "756020",
            timingsOrHours = "10:00 AM - 05:00 PM (Mon-Sat)",
            affiliationOrAuthority = "UGC & Govt of Odisha • Governs Balasore & Bhadrak Colleges",
            programsOrServices = listOf("PG: MCA, MBA, LL.M, Biotechnology, Geology, Applied Physics", "Integrated B.Ed-M.Ed", "Ph.D Research", "Central Library & Hostels"),
            highlights = "Premier state university of North Odisha named after Vyasakabi Fakir Mohan Senapati, with both Nuapadhi & Mallikashpur campuses.",
            phone = "06782-275768",
            websiteUrl = "https://fmuniversity.nic.in",
            latitude = 21.5472,
            longitude = 86.8154
        ),
        DistrictDirectoryEntry(
            id = "col_fm_autonomous",
            name = "Fakir Mohan Autonomous College",
            odiaName = "ଫକୀର ମୋହନ ସ୍ୱୟଂଶାସିତ ମହାବିଦ୍ୟାଳୟ",
            category = DirectoryEntityCategory.COLLEGES_UNIVERSITIES,
            subType = "Govt Autonomous Degree & Higher Secondary College",
            blockOrArea = "Balasore Town",
            address = "Azimabad, Near Police Line, Balasore",
            pinCode = "756001",
            timingsOrHours = "09:30 AM - 04:30 PM (Mon-Sat)",
            affiliationOrAuthority = "NAAC 'A' Grade • Affiliated to FM University & CHSE Odisha",
            programsOrServices = listOf("+2 Higher Secondary", "+3 UG Honours (Arts, Science, Commerce)", "PG Departments", "Self-Financing IT & BBA"),
            highlights = "Established in 1944 as Balasore College; the historic flagship autonomous degree college of northern Odisha.",
            phone = "06782-262018",
            websiteUrl = "https://fmcollege.ac.in",
            latitude = 21.4998,
            longitude = 86.9182
        ),
        DistrictDirectoryEntry(
            id = "col_kks_womens",
            name = "Kuntala Kumari Sabat (KKS) Women's College",
            odiaName = "କୁନ୍ତଳା କୁମାରୀ ସାବତ ମହିଳା ମହାବିଦ୍ୟାଳୟ",
            category = DirectoryEntityCategory.COLLEGES_UNIVERSITIES,
            subType = "Govt Women's Degree & PG College",
            blockOrArea = "Balasore Town",
            address = "Motiganj / Jail Road Corridor, Balasore",
            pinCode = "756001",
            timingsOrHours = "09:30 AM - 04:30 PM (Mon-Sat)",
            affiliationOrAuthority = "Govt of Odisha • Affiliated to Fakir Mohan University",
            programsOrServices = listOf("+2 & +3 UG (Arts, Science, Commerce)", "PG Programs", "Girls Hostel", "NSS & NCC Wings"),
            highlights = "Named after renowned Odia poet Dr. Kuntala Kumari Sabat; leading center for women's higher education in Balasore.",
            phone = "06782-262432",
            websiteUrl = "https://kksgovwc.org",
            latitude = 21.4916,
            longitude = 86.9362
        ),
        DistrictDirectoryEntry(
            id = "col_un_soro",
            name = "Upendra Nath (U.N.) College, Soro",
            odiaName = "ଉପେନ୍ଦ୍ର ନାଥ (U.N.) କଲେଜ, ସୋର",
            category = DirectoryEntityCategory.COLLEGES_UNIVERSITIES,
            subType = "Govt-Aided Degree & Autonomous-Track College",
            blockOrArea = "Soro",
            address = "Soro Town, NH-16 Corridor, Dist-Balasore",
            pinCode = "756045",
            timingsOrHours = "09:30 AM - 04:30 PM (Mon-Sat)",
            affiliationOrAuthority = "NAAC Accredited • Fakir Mohan University & CHSE",
            programsOrServices = listOf("+2 & +3 Arts, Science, Commerce", "Computer Science & Vocational", "Sports & NCC"),
            highlights = "Major higher education anchor serving Soro, Khaira, Simulia, and Bahanaga blocks.",
            phone = "06788-221145",
            websiteUrl = "https://uncollegesoro.org",
            latitude = 21.2874,
            longitude = 86.6852
        ),
        DistrictDirectoryEntry(
            id = "col_dinakrushna_jaleswar",
            name = "Dinakrushna (D.K.) College, Jaleswar",
            odiaName = "ଦୀନକୃଷ୍ଣ କଲେଜ, ଜଳେଶ୍ୱର",
            category = DirectoryEntityCategory.COLLEGES_UNIVERSITIES,
            subType = "Co-Ed Degree College",
            blockOrArea = "Jaleswar",
            address = "At/PO-TotaPada, Jaleswar, Dist-Balasore",
            pinCode = "756032",
            timingsOrHours = "09:30 AM - 04:30 PM (Mon-Sat)",
            affiliationOrAuthority = "NAAC Accredited • Affiliated to Fakir Mohan University",
            programsOrServices = listOf("+2 Higher Secondary", "+3 UG Honours in Arts, Science & Commerce", "Library & Hostels"),
            highlights = "Named after classic Odia poet Dinakrushna Das; flagship college for the Jaleswar sub-division.",
            phone = "06781-222230",
            websiteUrl = "https://dinakrushnacollege.org.in",
            latitude = 21.8010,
            longitude = 87.2110
        ),
        DistrictDirectoryEntry(
            id = "col_nilagiri",
            name = "Nilagiri College, Raj-Nilagiri",
            odiaName = "ନୀଳଗିରି ମହାବିଦ୍ୟାଳୟ, ରାଜ-ନୀଳଗିରି",
            category = DirectoryEntityCategory.COLLEGES_UNIVERSITIES,
            subType = "Block Degree & +2 College",
            blockOrArea = "Nilagiri",
            address = "College Road, Raj-Nilagiri, Dist-Balasore",
            pinCode = "756040",
            timingsOrHours = "09:30 AM - 04:00 PM (Mon-Sat)",
            affiliationOrAuthority = "Fakir Mohan University & CHSE Odisha",
            programsOrServices = listOf("+2 & +3 UG Arts, Science & Commerce", "Youth Red Cross & NSS"),
            highlights = "Serves students across Nilagiri, Oupada, and Kuldiha foothill panchayats.",
            phone = "06782-240214",
            latitude = 21.4648,
            longitude = 86.7685
        ),
        DistrictDirectoryEntry(
            id = "col_remuna_degree",
            name = "Remuna Degree College",
            odiaName = "ରେମୁଣା ଡିଗ୍ରୀ କଲେଜ",
            category = DirectoryEntityCategory.COLLEGES_UNIVERSITIES,
            subType = "General Degree College",
            blockOrArea = "Remuna",
            address = "Remuna Bazar Corridor, Dist-Balasore",
            pinCode = "756019",
            timingsOrHours = "09:30 AM - 04:00 PM (Mon-Sat)",
            affiliationOrAuthority = "Affiliated to Fakir Mohan University",
            programsOrServices = listOf("B.A., B.Sc. & B.Com Honours", "SAMS Odisha Counseling"),
            highlights = "Important higher education hub serving Remuna NAC and adjoining rural sectors.",
            phone = "06782-275240",
            latitude = 21.5284,
            longitude = 86.8740
        ),
        DistrictDirectoryEntry(
            id = "col_balasore_law",
            name = "Balasore Law College",
            odiaName = "ବାଲେଶ୍ୱର ଆଇନ ମହାବିଦ୍ୟାଳୟ (Law College)",
            category = DirectoryEntityCategory.COLLEGES_UNIVERSITIES,
            subType = "Bar Council Recognized Legal Institution",
            blockOrArea = "Balasore Town",
            address = "OT Road / Near Collectorate & District Court, Balasore",
            pinCode = "756001",
            timingsOrHours = "08:00 AM - 03:00 PM (Mon-Sat)",
            affiliationOrAuthority = "Bar Council of India (BCI) • Fakir Mohan University",
            programsOrServices = listOf("3-Year LL.B", "5-Year Integrated B.A. LL.B", "Moot Court & Legal Aid Clinic"),
            highlights = "Dedicated law college adjacent to the Balasore District Court training regional advocates and judiciary aspirants.",
            phone = "06782-262910",
            latitude = 21.4912,
            longitude = 86.9230
        ),
        DistrictDirectoryEntry(
            id = "col_basta_ln",
            name = "Laxminarayan (L.N.) College, Basta & RIHS Bhograi",
            odiaName = "ଲକ୍ଷ୍ମୀନାରାୟଣ କଲେଜ (ବସ୍ତା) ଓ ଆର.ଆଇ.ଏଚ୍.ଏସ୍. (ଭୋଗରାଇ)",
            category = DirectoryEntityCategory.COLLEGES_UNIVERSITIES,
            subType = "Block Degree Colleges (Basta & Bhograi)",
            blockOrArea = "Basta / Bhograi",
            address = "Basta Town (756029) & Jaleswar-Chandaneswar Road, Bhograi",
            pinCode = "756029",
            timingsOrHours = "09:30 AM - 04:30 PM (Mon-Sat)",
            affiliationOrAuthority = "Fakir Mohan University • SAMS Odisha",
            programsOrServices = listOf("+3 UG Arts, Science & Commerce", "Rural Higher Education Outreach", "Scholarship Helpdesk"),
            highlights = "Includes Laxminarayan College (Basta), RIHS Bhograi, and Subarnarekha Mahavidyalaya (Baliapal).",
            phone = "06781-233215",
            latitude = 21.6935,
            longitude = 87.0652
        )
    )

    val engineeringList: List<DistrictDirectoryEntry> = listOf(
        DistrictDirectoryEntry(
            id = "eng_bcet",
            name = "Balasore College of Engineering & Technology (BCET)",
            odiaName = "ବାଲେଶ୍ୱର କଲେଜ ଅଫ୍ ଇଞ୍ଜିନିୟରିଂ ଏଣ୍ଡ ଟେକ୍ନୋଲୋଜି (BCET)",
            category = DirectoryEntityCategory.ENGINEERING,
            subType = "B.Tech, M.Tech, MCA & MBA Engineering College",
            blockOrArea = "Sergarh / Remuna",
            address = "NH-16, Sergarh, Balasore",
            pinCode = "756060",
            timingsOrHours = "09:00 AM - 04:30 PM (Mon-Sat)",
            affiliationOrAuthority = "AICTE Approved • Affiliated to BPUT, Rourkela",
            programsOrServices = listOf("B.Tech (CSE, AI/ML, Electrical, Mechanical, Civil, ETC)", "M.Tech, MCA & MBA", "Campus Placement Cell"),
            highlights = "One of the oldest private BPUT engineering colleges in northern Odisha along NH-16 Sergarh.",
            phone = "06782-236045",
            websiteUrl = "https://bcetbalasore.ac.in",
            latitude = 21.4395,
            longitude = 86.8792
        ),
        DistrictDirectoryEntry(
            id = "eng_satyasai",
            name = "Satyasai Engineering College (SSEC) & School of Engineering",
            odiaName = "ସତ୍ୟସାଇ ଇଞ୍ଜିନିୟରିଂ କଲେଜ ଓ ପଲିଟେକ୍ନିକ୍",
            category = DirectoryEntityCategory.ENGINEERING,
            subType = "B.Tech, M.Tech & Diploma Engineering School",
            blockOrArea = "Chandipur Road / Kuruda",
            address = "Chandipur Sea Beach Road / Sungadia, Balasore",
            pinCode = "756002",
            timingsOrHours = "09:00 AM - 04:30 PM (Mon-Sat)",
            affiliationOrAuthority = "AICTE • BPUT (B.Tech/M.Tech) & SCTE&VT Odisha (Diploma)",
            programsOrServices = listOf("B.Tech (Civil, CSE, EEE, Mechanical, ETC, AE&I)", "M.Tech (Mechanical, CSE, ECE)", "Diploma Engineering"),
            highlights = "Offers both undergraduate/postgraduate B.Tech/M.Tech and Diploma School of Engineering streams.",
            phone = "06781-242482",
            websiteUrl = "https://satyasaienggcollege.edu.in",
            latitude = 21.4715,
            longitude = 86.9685
        ),
        DistrictDirectoryEntry(
            id = "eng_srinix",
            name = "Srinix College of Engineering (SCE)",
            odiaName = "ଶ୍ରୀନିକ୍ସ କଲେଜ ଅଫ୍ ଇଞ୍ଜିନିୟରିଂ",
            category = DirectoryEntityCategory.ENGINEERING,
            subType = "B.Tech Engineering College",
            blockOrArea = "Balasore Town (Ranipatna)",
            address = "Ranipatna, Balasore",
            pinCode = "756001",
            timingsOrHours = "09:00 AM - 04:30 PM (Mon-Sat)",
            affiliationOrAuthority = "AICTE Approved • BPUT Rourkela",
            programsOrServices = listOf("B.Tech Civil Engineering", "B.Tech Computer Science & Engineering", "B.Tech Electrical & Mechanical", "Skill Labs"),
            highlights = "Centrally accessible B.Tech engineering campus located in Ranipatna, Balasore town.",
            phone = "9438083652",
            websiteUrl = "https://srinix.org",
            latitude = 21.4910,
            longitude = 86.9128
        ),
        DistrictDirectoryEntry(
            id = "eng_govt_polytechnic",
            name = "Government Polytechnic, Balasore",
            odiaName = "ସରକାରୀ ପଲିଟେକ୍ନିକ୍, ବାଲେଶ୍ୱର",
            category = DirectoryEntityCategory.ENGINEERING,
            subType = "Govt Diploma Engineering School",
            blockOrArea = "Remuna (Bidyadharpur)",
            address = "At-Bidyadharpur, PO-Remuna, Dist-Balasore",
            pinCode = "756019",
            timingsOrHours = "09:30 AM - 05:00 PM (Mon-Sat)",
            affiliationOrAuthority = "Govt of Odisha SD&TE Dept • AICTE & SCTE&VT Odisha",
            programsOrServices = listOf("Diploma Civil, Electrical & Mechanical", "Diploma E&TC", "Computer Engineering & IoT", "Partially Residential Hostels"),
            highlights = "Premier government-run partially residential polytechnic offering subsidized engineering diplomas.",
            phone = "06782-275577",
            websiteUrl = "https://gpbalasore.org.in",
            latitude = 21.5318,
            longitude = 86.8810
        ),
        DistrictDirectoryEntry(
            id = "eng_cipet",
            name = "CIPET: Centre for Skilling & Technical Support (CSTS)",
            odiaName = "ସିପେଟ୍ (CIPET) ବାଲେଶ୍ୱର କୌଶଳ କେନ୍ଦ୍ର",
            category = DirectoryEntityCategory.ENGINEERING,
            subType = "Central Govt Technical & Plastics Engineering Institute",
            blockOrArea = "Balgopalpur",
            address = "Balgopalpur Industrial Estate, Balasore",
            pinCode = "756020",
            timingsOrHours = "09:00 AM - 05:30 PM (Mon-Fri)",
            affiliationOrAuthority = "Ministry of Chemicals & Fertilizers, Govt of India • AICTE",
            programsOrServices = listOf("Diploma in Plastics Technology (DPT)", "Diploma in Mould Technology (DPMT)", "CAD/CAM & CNC Tooling", "100% Industry Placement"),
            highlights = "Central government specialized technical & manufacturing skilling centre situated inside NOCCI Balgopalpur Industrial Estate.",
            phone = "06782-275855",
            websiteUrl = "https://cipet.gov.in",
            latitude = 21.5005,
            longitude = 86.8665
        ),
        DistrictDirectoryEntry(
            id = "eng_mems",
            name = "Modern Engineering & Management Studies (MEMS)",
            odiaName = "ମଡର୍ଣ୍ଣ ଇଞ୍ଜିନିୟରିଂ ଏଣ୍ଡ ମ୍ୟାନେଜମେଣ୍ଟ ଷ୍ଟଡିଜ୍",
            category = DirectoryEntityCategory.ENGINEERING,
            subType = "Engineering & Polytechnic Campus",
            blockOrArea = "Kuruda",
            address = "Banaparia, NH-16, Kuruda, Balasore",
            pinCode = "756056",
            timingsOrHours = "09:00 AM - 04:30 PM (Mon-Sat)",
            affiliationOrAuthority = "AICTE • BPUT & SCTE&VT Odisha",
            programsOrServices = listOf("B.Tech Engineering", "Diploma Polytechnic", "Workshops & Transport"),
            highlights = "Engineering and diploma campus located along the NH-16 Kuruda educational corridor.",
            phone = "06782-255444",
            latitude = 21.4622,
            longitude = 86.8965
        ),
        DistrictDirectoryEntry(
            id = "eng_govt_iti",
            name = "Government ITI, Balasore (Centre of Excellence)",
            odiaName = "ସରକାରୀ ଆଇ.ଟି.ଆଇ. (ITI), ବାଲେଶ୍ୱର",
            category = DirectoryEntityCategory.ENGINEERING,
            subType = "Govt Industrial Training School (NCVT)",
            blockOrArea = "Balasore Town",
            address = "Station Road / ITI Square, Balasore",
            pinCode = "756001",
            timingsOrHours = "09:00 AM - 05:00 PM (Mon-Sat)",
            affiliationOrAuthority = "Directorate General of Training (NCVT) • SAMS Odisha",
            programsOrServices = listOf("Electrician & Fitter", "CNC Machining & Turner", "Mechanic Motor Vehicle & Welder", "Sudakshya Free Tuition for Girls"),
            highlights = "Government Centre of Excellence vocational engineering school at ITI Square feeding regional industry & railways.",
            phone = "06782-262285",
            websiteUrl = "https://itibalasore.org",
            latitude = 21.4955,
            longitude = 86.9242
        ),
        DistrictDirectoryEntry(
            id = "eng_jiet_rit",
            name = "Jhadeswar Institute (JIET) & Ramarani Institute of Technology (RIT)",
            odiaName = "ଝାଡ଼େଶ୍ୱର ଇନଷ୍ଟିଚ୍ୟୁଟ୍ (JIET) ଓ ରମାରାଣୀ ଟେକ୍ନୋଲୋଜି",
            category = DirectoryEntityCategory.ENGINEERING,
            subType = "Private Polytechnic & Diploma Engineering Schools",
            blockOrArea = "Balasore Sadar",
            address = "Kuruda / Srikona Corridor, Dist-Balasore",
            pinCode = "756056",
            timingsOrHours = "09:00 AM - 04:30 PM (Mon-Sat)",
            affiliationOrAuthority = "AICTE & SCTE&VT Odisha",
            programsOrServices = listOf("3-Year Engineering Diploma (Mechanical, Electrical, Civil, ETC)", "Lateral Entry Support"),
            highlights = "Prominent private polytechnic schools offering SCTE&VT engineering diplomas in Balasore district.",
            phone = "06782-255712",
            latitude = 21.4680,
            longitude = 86.9050
        )
    )

    val medicalCollegesList: List<DistrictDirectoryEntry> = listOf(
        DistrictDirectoryEntry(
            id = "medcol_fmmch",
            name = "Fakir Mohan Medical College & Hospital (FM MCH)",
            odiaName = "ଫକୀର ମୋହନ ମେଡିକାଲ କଲେଜ ଓ ହସ୍ପିଟାଲ",
            category = DirectoryEntityCategory.MEDICAL_COLLEGES,
            subType = "Govt Medical College (MBBS, MD/MS & Paramedical)",
            blockOrArea = "Remuna",
            address = "Januganj-Remuna Bypass (SH-19), Balasore",
            pinCode = "756019",
            timingsOrHours = "Academic 08:30 AM - 04:30 PM • Hospital 24x7",
            affiliationOrAuthority = "NMC Recognized • Govt of Odisha • Affiliated to Odisha Univ of Health Sciences",
            programsOrServices = listOf("MBBS (100 Seats/Yr via NEET-UG)", "MD/MS Postgraduate", "DMLT & DMRT Paramedical", "650-Bed Teaching Hospital"),
            highlights = "North Odisha's flagship government medical college with attached tertiary hospital and Nidan 24x7 diagnostics.",
            phone = "06782-262007",
            websiteUrl = "https://fmmchbalasore.nic.in",
            latitude = 21.5186,
            longitude = 86.8842
        ),
        DistrictDirectoryEntry(
            id = "medcol_dhh_nursing",
            name = "Government School of Nursing, DHH Balasore",
            odiaName = "ସରକାରୀ ନର୍ସିଂ ସ୍କୁଲ (DHH ବାଲେଶ୍ୱର)",
            category = DirectoryEntityCategory.MEDICAL_COLLEGES,
            subType = "Govt Nursing School (GNM)",
            blockOrArea = "Balasore Town",
            address = "DHH Campus, Kacheri Road, Balasore",
            pinCode = "756001",
            timingsOrHours = "08:30 AM - 04:00 PM (Mon-Sat)",
            affiliationOrAuthority = "Odisha Nurses & Midwives Council (ONMC) • INC Recognized",
            programsOrServices = listOf("General Nursing & Midwifery (GNM)", "Clinical Rotations at DHH & FMMCH", "Govt Hostel"),
            highlights = "State-run nursing training school inside the District Headquarters Hospital campus.",
            phone = "06782-262244",
            latitude = 21.4926,
            longitude = 86.9250
        ),
        DistrictDirectoryEntry(
            id = "medcol_kalinga_nursing",
            name = "Kalinga Nursing School, Balasore",
            odiaName = "କଳିଙ୍ଗ ନର୍ସିଂ ସ୍କୁଲ, ବାଲେଶ୍ୱର",
            category = DirectoryEntityCategory.MEDICAL_COLLEGES,
            subType = "ANM, GNM & B.Sc. Nursing Institute",
            blockOrArea = "Balia / Balasore",
            address = "At-Balia, Near Bhimpura Chhak, PO-Balia, Balasore",
            pinCode = "756056",
            timingsOrHours = "09:00 AM - 04:30 PM (Mon-Sat)",
            affiliationOrAuthority = "INC & ONMC Recognized • Govt of Odisha Approved",
            programsOrServices = listOf("B.Sc. Nursing", "GNM (3 Years)", "ANM Health Worker", "Hospital Clinical Training"),
            highlights = "Established nursing institution in Balia training nurses across ANM, GNM, and B.Sc. tracks.",
            phone = "9437296647",
            websiteUrl = "https://kalinganursingschool.in",
            latitude = 21.4785,
            longitude = 86.9195
        ),
        DistrictDirectoryEntry(
            id = "medcol_bims_devs",
            name = "Balasore Institute of Medical Science & Dev's College of Nursing",
            odiaName = "ବାଲେଶ୍ୱର ମେଡିକାଲ ସାଇନ୍ସ ଓ ଦେବସ୍ ନର୍ସିଂ କଲେଜ",
            category = DirectoryEntityCategory.MEDICAL_COLLEGES,
            subType = "Private Nursing & Allied Health Colleges",
            blockOrArea = "Balasore Sadar / Bhograi",
            address = "Kuruda Bypass & Balasore Town Medical Corridor",
            pinCode = "756056",
            timingsOrHours = "09:00 AM - 04:30 PM (Mon-Sat)",
            affiliationOrAuthority = "Odisha Nurses & Midwives Council • OUHS Bhubaneswar",
            programsOrServices = listOf("B.Sc. Nursing", "GNM Nursing", "OT & Dialysis Technician Courses"),
            highlights = "Private nursing and paramedical institutions preparing allied healthcare professionals across Balasore & Bhograi.",
            phone = "9437188220",
            latitude = 21.4660,
            longitude = 86.9012
        ),
        DistrictDirectoryEntry(
            id = "medcol_kips_pharmacy",
            name = "Kalinga Institute of Pharmaceutical Sciences (KIPS)",
            odiaName = "କଳିଙ୍ଗ ଫାର୍ମାସିୟୁଟିକାଲ ସାଇନ୍ସ କଲେଜ (KIPS)",
            category = DirectoryEntityCategory.MEDICAL_COLLEGES,
            subType = "Pharmacy College (D.Pharm)",
            blockOrArea = "Sergarh / Khantapada",
            address = "Biruan (Near Hari Marine), PO-Sergarh, PS-Khantapada, Balasore",
            pinCode = "756040",
            timingsOrHours = "09:00 AM - 04:30 PM (Mon-Sat)",
            affiliationOrAuthority = "Pharmacy Council of India (PCI), New Delhi • OSBP",
            programsOrServices = listOf("Diploma in Pharmacy (D.Pharm - 2 Years)", "Pharmaceutics & Pharmacology Labs", "Clinical Internships"),
            highlights = "PCI-approved pharmacy college with city office in Balia and main training campus at Biruan, Sergarh.",
            phone = "9437296648",
            websiteUrl = "https://kipsbls.org",
            latitude = 21.4280,
            longitude = 86.8680
        ),
        DistrictDirectoryEntry(
            id = "medcol_ips_jaleswar",
            name = "Institute of Pharmaceutical Sciences (IPS), Jaleswar",
            odiaName = "ଇନଷ୍ଟିଚ୍ୟୁଟ୍ ଅଫ୍ ଫାର୍ମାସିୟୁଟିକାଲ ସାଇନ୍ସ, ଜଳେଶ୍ୱର",
            category = DirectoryEntityCategory.MEDICAL_COLLEGES,
            subType = "Degree & Diploma Pharmacy College",
            blockOrArea = "Jaleswar",
            address = "Jaleswar Town, Dist-Balasore",
            pinCode = "756032",
            timingsOrHours = "09:30 AM - 04:30 PM (Mon-Sat)",
            affiliationOrAuthority = "PCI New Delhi • BPUT Rourkela",
            programsOrServices = listOf("B.Pharm (4 Years)", "D.Pharm (2 Years)", "Drug Formulation & QC Labs"),
            highlights = "Key pharmacy institution in northern Balasore offering B.Pharm & D.Pharm via OJEE counseling.",
            phone = "06781-222810",
            websiteUrl = "https://ipsjaleswar.org.in",
            latitude = 21.8045,
            longitude = 87.2145
        ),
        DistrictDirectoryEntry(
            id = "medcol_nityananda_paramedical",
            name = "Nityananda College of Pharmacy & Kalinga Paramedical Jaleswar",
            odiaName = "ନିତ୍ୟାନନ୍ଦ ଫାର୍ମାସି ଓ କଳିଙ୍ଗ ପାରାମେଡିକାଲ ଜଳେଶ୍ୱର",
            category = DirectoryEntityCategory.MEDICAL_COLLEGES,
            subType = "Pharmacy & Paramedical Colleges",
            blockOrArea = "Balasore / Jaleswar",
            address = "Balasore Sadar & Nayabazar, Jamalpur Road, Jaleswar",
            pinCode = "756032",
            timingsOrHours = "09:00 AM - 04:30 PM (Mon-Sat)",
            affiliationOrAuthority = "PCI / State Paramedical Board Odisha",
            programsOrServices = listOf("D.Pharm / B.Pharm", "DMLT (Medical Lab Tech)", "Diploma in Physiotherapy & X-Ray Tech"),
            highlights = "Combined pharmacy and paramedical diagnostic training centers across Balasore & Jaleswar.",
            phone = "06781-223140",
            latitude = 21.8030,
            longitude = 87.2165
        )
    )

    val anganwadiIcdsList: List<DistrictDirectoryEntry> = listOf(
        DistrictDirectoryEntry(
            id = "awc_balasore_urban",
            name = "Balasore Urban ICDS Project (31 Municipal Wards)",
            odiaName = "ବାଲେଶ୍ୱର ସହରାଞ୍ଚଳ ICDS ପ୍ରକଳ୍ପ (୩୧ ୱାର୍ଡ ଅଙ୍ଗନବାଡ଼ି)",
            category = DirectoryEntityCategory.ANGANWADI,
            subType = "Urban ICDS Anganwadi Network",
            blockOrArea = "Balasore Town",
            address = "CDPO Office Urban, Collectorate / Sahadevkhunta-Motiganj Wards, Balasore",
            pinCode = "756001",
            timingsOrHours = "07:30 AM - 12:30 PM (Mon-Sat) • VHND Tue/Fri",
            affiliationOrAuthority = "Dept of WCD, Odisha • Poshan Tracker & Mamata Scheme",
            programsOrServices = listOf("Hot Cooked Meal & Take-Home Ration (THR)", "Preschool ECCE (3-6 yrs)", "Mamata Diwas & Immunization", "Growth Monitoring"),
            highlights = "Covers Anganwadi Centres (AWCs) across all 31 Balasore municipal wards including Puruna Balasore, Manikhamb, Gopalgaon, Station Bazar & Azimabad.",
            phone = "06782-262244",
            websiteUrl = "https://balasore.odisha.gov.in",
            latitude = 21.4932,
            longitude = 86.9310
        ),
        DistrictDirectoryEntry(
            id = "awc_balasore_sadar",
            name = "Balasore Sadar ICDS Project & Anganwadi Sectors",
            odiaName = "ବାଲେଶ୍ୱର ସଦର ICDS ପ୍ରକଳ୍ପ ଓ ଅଙ୍ଗନବାଡ଼ି କେନ୍ଦ୍ର",
            category = DirectoryEntityCategory.ANGANWADI,
            subType = "Rural Block ICDS & AWC Network",
            blockOrArea = "Balasore Sadar",
            address = "CDPO Office Sadar, Block Campus, Kuruda / Chandipur Belt",
            pinCode = "756056",
            timingsOrHours = "07:30 AM - 12:30 PM (Mon-Sat)",
            affiliationOrAuthority = "WCD & Mission Shakti Odisha • Balasore District ICDS Cell",
            programsOrServices = listOf("Supplementary Nutrition (SNP)", "Chhatua & Egg Distribution", "Pregnant/Lactating Mother Checkup", "Adolescent Anemia IFA"),
            highlights = "Administers rural & coastal AWCs across Kasipada, Haladipada, Kuruda, and Chandipur gram panchayats.",
            phone = "06782-262310",
            latitude = 21.4710,
            longitude = 86.9060
        ),
        DistrictDirectoryEntry(
            id = "awc_remuna",
            name = "Remuna ICDS Project & Anganwadi Centres",
            odiaName = "ରେମୁଣା ICDS ପ୍ରକଳ୍ପ ଓ ଅଙ୍ଗନବାଡ଼ି କେନ୍ଦ୍ର",
            category = DirectoryEntityCategory.ANGANWADI,
            subType = "Block ICDS & Sector AWCs",
            blockOrArea = "Remuna",
            address = "CDPO Office, Remuna Block Complex, Balasore",
            pinCode = "756019",
            timingsOrHours = "07:30 AM - 12:30 PM (Mon-Sat)",
            affiliationOrAuthority = "Directorate of ICDS & Social Welfare, Odisha",
            programsOrServices = listOf("Poshan Abhiyaan Growth Tracking", "Mamata Maternal Benefit", "Preschool Kit & THR", "Mo Upakari Bagicha"),
            highlights = "Manages Anganwadi sectors across Remuna, Januganj, Balgopalpur, Sergarh, and Nuapadhi panchayats.",
            phone = "06782-275180",
            latitude = 21.5290,
            longitude = 86.8750
        ),
        DistrictDirectoryEntry(
            id = "awc_soro",
            name = "Soro ICDS Project & Anganwadi Centres",
            odiaName = "ସୋର ICDS ପ୍ରକଳ୍ପ ଓ ଅଙ୍ଗନବାଡ଼ି କେନ୍ଦ୍ର",
            category = DirectoryEntityCategory.ANGANWADI,
            subType = "Block & Municipality ICDS Network",
            blockOrArea = "Soro",
            address = "CDPO Office, Soro Block Square, Balasore",
            pinCode = "756045",
            timingsOrHours = "07:30 AM - 12:30 PM (Mon-Sat)",
            affiliationOrAuthority = "WCD Dept Odisha • Poshan Tracker Live",
            programsOrServices = listOf("Urban & Rural SNP Feeding", "VHND Immunization at AWCs", "Pre-School Readiness", "Malnutrition Referral (NRC)"),
            highlights = "Covers Soro Municipality wards and rural gram panchayats including Bagudi, Anantapur, and Gopalpur belt.",
            phone = "06788-221125",
            latitude = 21.2882,
            longitude = 86.6880
        ),
        DistrictDirectoryEntry(
            id = "awc_jaleswar",
            name = "Jaleswar ICDS Project & Subarnarekha Belt AWCs",
            odiaName = "ଜଳେଶ୍ୱର ICDS ପ୍ରକଳ୍ପ ଓ ଅଙ୍ଗନବାଡ଼ି କେନ୍ଦ୍ର",
            category = DirectoryEntityCategory.ANGANWADI,
            subType = "Border & Flood-Belt ICDS Network",
            blockOrArea = "Jaleswar",
            address = "CDPO Office, Jaleswar Block Complex, Balasore",
            pinCode = "756032",
            timingsOrHours = "07:30 AM - 12:30 PM (Mon-Sat)",
            affiliationOrAuthority = "WCD Odisha • Jaleswar Sub-Division",
            programsOrServices = listOf("THR Dry Ration Distribution", "Monsoon Flood Nutrition Continuity", "Child Immunization", "Mamata Registration"),
            highlights = "Serves Jaleswar Municipality & Subarnarekha basin gram panchayats with flood-resilient AWC nutrition delivery.",
            phone = "06781-222130",
            latitude = 21.8050,
            longitude = 87.2130
        ),
        DistrictDirectoryEntry(
            id = "awc_bhograi",
            name = "Bhograi ICDS Project & Coastal Anganwadi Sectors",
            odiaName = "ଭୋଗରାଇ ICDS ପ୍ରକଳ୍ପ ଓ ଉପକୂଳ ଅଙ୍ଗନବାଡ଼ି",
            category = DirectoryEntityCategory.ANGANWADI,
            subType = "Coastal Block ICDS Project",
            blockOrArea = "Bhograi",
            address = "CDPO Office, Bhograi Block, Jaleswar-Chandaneswar Road",
            pinCode = "756036",
            timingsOrHours = "07:30 AM - 12:30 PM (Mon-Sat)",
            affiliationOrAuthority = "WCD Odisha • Bhograi Coastal Sectors",
            programsOrServices = listOf("Morning Cooked Meal & Eggs", "Take-Home Ration (THR)", "Coastal Maternal Care", "ECCE Play-Based Learning"),
            highlights = "Extensive coastal AWC coverage across Chandaneswar, Dehurda, Kumbhirgadi, and Talasari sectors.",
            phone = "06781-235210",
            latitude = 21.6480,
            longitude = 87.3450
        ),
        DistrictDirectoryEntry(
            id = "awc_nilagiri",
            name = "Nilagiri & Oupada ICDS Projects (Tribal & Hill Belt)",
            odiaName = "ନୀଳଗିରି ଓ ଔପଦା ICDS ପ୍ରକଳ୍ପ",
            category = DirectoryEntityCategory.ANGANWADI,
            subType = "Semi-Hilly & Tribal Outreach ICDS Network",
            blockOrArea = "Nilagiri / Oupada",
            address = "CDPO Offices, Raj-Nilagiri & Oupada Block Headquarters",
            pinCode = "756040",
            timingsOrHours = "07:30 AM - 12:30 PM (Mon-Sat)",
            affiliationOrAuthority = "WCD & Tribal Sub-Plan Odisha",
            programsOrServices = listOf("Special Nutrition for Tribal Hamlets", "SAM/MAM Child Recovery", "VHND Health Checkups", "Preschool ECCE"),
            highlights = "Reaches hill-foothill and forest-fringe habitations around Nilagiri, Sajanagarh, Ayodhya, and Kuldiha.",
            phone = "06782-240145",
            latitude = 21.4630,
            longitude = 86.7702
        ),
        DistrictDirectoryEntry(
            id = "awc_other_blocks",
            name = "Basta, Baliapal, Bahanaga, Khaira & Simulia ICDS Projects",
            odiaName = "ବସ୍ତା, ବାଲିଆପାଳ, ବାହାନଗା, ଖଇରା ଓ ସିମୁଳିଆ ICDS",
            category = DirectoryEntityCategory.ANGANWADI,
            subType = "5 Rural Block ICDS Hubs & Helpline",
            blockOrArea = "Basta / Baliapal / Khaira",
            address = "Respective Block CDPO Offices across Balasore District",
            pinCode = "756029",
            timingsOrHours = "07:30 AM - 12:30 PM • Helpline 181 / 1098 (24x7)",
            affiliationOrAuthority = "DSWO Balasore • WCD Odisha (Balasore ICDS)",
            programsOrServices = listOf("SNP Hot Meals & Chhatua THR", "Mamata ₹10,000 Maternity Cash Benefit", "Childline 1098 & Women Helpline 181"),
            highlights = "Completes 100% coverage of all 12 rural blocks + Urban ICDS in Balasore district.",
            phone = "181",
            websiteUrl = "https://wcd.odisha.gov.in",
            latitude = 21.6910,
            longitude = 87.0640
        )
    )

    val additionalTemplesList: List<DistrictDirectoryEntry> = listOf(
        DistrictDirectoryEntry(
            id = "tpl_shyamrai_dehurda",
            name = "Shri Shyamrai Mandir, Dehurda",
            odiaName = "ଶ୍ରୀ ଶ୍ୟାମରାୟ ମନ୍ଦିର, ଦେହୁର୍ଦ୍ଦା",
            category = DirectoryEntityCategory.TEMPLES,
            subType = "Historic Vaishnava Temple",
            blockOrArea = "Bhograi / Jaleswar Belt",
            address = "Saraswatipur, Dehurda, Dist-Balasore",
            pinCode = "756036",
            timingsOrHours = "06:00 AM - 08:30 PM",
            affiliationOrAuthority = "Radha-Krishna Vaishnava Shrine",
            programsOrServices = listOf("Mangala Aarti", "Janmashtami & Dol Purnima", "Rasa Utsav & Kirtan"),
            highlights = "Beloved Radha-Krishna shrine in northern Balasore near the Jaleswar-Bhograi corridor.",
            latitude = 21.6620,
            longitude = 87.3480
        ),
        DistrictDirectoryEntry(
            id = "tpl_dakshin_kali_chouk",
            name = "Chouk Bazar Maa Dakshin Kali Mandap",
            odiaName = "ଚୌକ ବଜାର ମା' ଦକ୍ଷିଣ କାଳୀ ମଣ୍ଡପ",
            category = DirectoryEntityCategory.TEMPLES,
            subType = "Historic City Shakti Temple",
            blockOrArea = "Balasore Town",
            address = "Chouk Bazar, Puruna Balasore, Balasore",
            pinCode = "756001",
            timingsOrHours = "06:00 AM - 09:00 PM",
            affiliationOrAuthority = "Old Balasore Town Kali Mandap Trust",
            programsOrServices = listOf("Daily Sandhya Aarti", "Deepavali Shyama Puja Mela", "Amavasya Puja"),
            highlights = "Centuries-old community Kali worship center in Puruna Balasore famous for grand Kali Puja.",
            latitude = 21.4918,
            longitude = 86.9410
        ),
        DistrictDirectoryEntry(
            id = "tpl_balia_jagannath",
            name = "Balia Sri Jagannath Temple",
            odiaName = "ବାଲିଆ ଶ୍ରୀ ଜଗନ୍ନାଥ ମନ୍ଦିର",
            category = DirectoryEntityCategory.TEMPLES,
            subType = "Town Jagannath Shrine",
            blockOrArea = "Balasore Town",
            address = "Balia, Near OT Road, Balasore",
            pinCode = "756056",
            timingsOrHours = "05:30 AM - 08:30 PM",
            affiliationOrAuthority = "Jagannath Mandir Committee, Balia",
            programsOrServices = listOf("Daily Dwara Phita & Bhog", "Annual Ratha Yatra", "Snana Purnima"),
            highlights = "Active town temple celebrating traditional Odia Jagannath festivals and Ratha Yatra.",
            latitude = 21.4810,
            longitude = 86.9145
        ),
        DistrictDirectoryEntry(
            id = "tpl_patneswari_maa",
            name = "Maa Patneswari & Gramadevi Shakti Temple, Balasore",
            odiaName = "ମା' ପାଟଣେଶ୍ୱରୀ ଓ ଗ୍ରାମଦେବୀ ଶକ୍ତି ପୀଠ",
            category = DirectoryEntityCategory.TEMPLES,
            subType = "Regional Shakti Peetha",
            blockOrArea = "Balasore Town / Basta",
            address = "Old Trade Corridor, Balasore",
            pinCode = "756001",
            timingsOrHours = "06:00 AM - 08:00 PM",
            affiliationOrAuthority = "Regional Shakti Heritage Shrine",
            programsOrServices = listOf("Navaratri & Durga Puja", "Chaitra Tuesdays", "Prasad Distribution"),
            highlights = "Revered local Shakti shrine deeply connected to Balasore's historic trade-route traditions.",
            latitude = 21.4940,
            longitude = 86.9390
        ),
        DistrictDirectoryEntry(
            id = "tpl_soro_jagannath",
            name = "Soro Sri Jagannath & Chandi Temple",
            odiaName = "ସୋର ଶ୍ରୀ ଜଗନ୍ନାଥ ଓ ମା' ଚଣ୍ଡୀ ମନ୍ଦିର",
            category = DirectoryEntityCategory.TEMPLES,
            subType = "Town Heritage Temple",
            blockOrArea = "Soro",
            address = "Soro Town Bazar, NH-16, Balasore",
            pinCode = "756045",
            timingsOrHours = "05:30 AM - 08:30 PM",
            affiliationOrAuthority = "Soro Temple Endowment Committee",
            programsOrServices = listOf("Ratha Yatra", "Shakti Navaratri", "Evening Bhajan Sandhya"),
            highlights = "Historic transit-town shrine in Soro visited by pilgrims along the NH-16 Jagannath corridor.",
            latitude = 21.2895,
            longitude = 86.6880
        )
    )

    val blockChcHospitalsExtra: List<DistrictDirectoryEntry> = listOf(
        DistrictDirectoryEntry(
            id = "hosp_chc_basta",
            name = "UGPHC / CHC Basta & Railway Accident Care",
            odiaName = "ବସ୍ତା ଗୋଷ୍ଠୀ ସ୍ୱାସ୍ଥ୍ୟ କେନ୍ଦ୍ର (CHC)",
            category = DirectoryEntityCategory.HOSPITALS,
            subType = "Govt Block Community Health Centre",
            blockOrArea = "Basta",
            address = "Basta Bazar, NH-60 Corridor, Dist-Balasore",
            pinCode = "756029",
            timingsOrHours = "24x7 Casualty • OPD 08:00 AM - 12:00 PM & 04:00 PM - 06:00 PM",
            affiliationOrAuthority = "Govt of Odisha Health Dept • BSKY & Niramaya",
            programsOrServices = listOf("24x7 Emergency & Snakebite Ward", "Labor Room & Maternity", "Nidan Free Lab", "108 Ambulance Hub"),
            highlights = "Primary referral hospital for Basta, Amarda Road, and NH-60 travelers.",
            phone = "06781-233108",
            latitude = 21.6940,
            longitude = 87.0645
        ),
        DistrictDirectoryEntry(
            id = "hosp_chc_bhograi_baliapal",
            name = "CHC Bhograi (Jaleswarpur) & CHC Baliapal",
            odiaName = "ଭୋଗରାଇ ଓ ବାଲିଆପାଳ ଗୋଷ୍ଠୀ ସ୍ୱାସ୍ଥ୍ୟ କେନ୍ଦ୍ର",
            category = DirectoryEntityCategory.HOSPITALS,
            subType = "Coastal Govt Block Hospitals",
            blockOrArea = "Bhograi / Baliapal",
            address = "Jaleswarpur (Bhograi) & Baliapal Town, Balasore",
            pinCode = "756036",
            timingsOrHours = "24x7 Emergency • OPD Morning & Evening",
            affiliationOrAuthority = "Govt of Odisha Health Dept • BSKY & Niramaya",
            programsOrServices = listOf("24x7 Emergency & Trauma", "Maternal & Newborn Care", "Anti-Venom & Cyclone Medical Aid"),
            highlights = "Lifeline public hospitals serving eastern coastal blocks of Bhograi and Baliapal.",
            phone = "06781-235108",
            latitude = 21.6455,
            longitude = 87.3490
        ),
        DistrictDirectoryEntry(
            id = "hosp_chc_remuna_bahanaga",
            name = "CHC Remuna & CHC Bahanaga / Khaira",
            odiaName = "ରେମୁଣା, ବାହାନଗା ଓ ଖଇରା CHC",
            category = DirectoryEntityCategory.HOSPITALS,
            subType = "Block Primary & Community Health Centres",
            blockOrArea = "Remuna / Bahanaga / Khaira",
            address = "Remuna Town, Bahanaga NH-16 & Khaira Bazar, Balasore",
            pinCode = "756019",
            timingsOrHours = "24x7 Casualty & Maternity • OPD Daily",
            affiliationOrAuthority = "Govt of Odisha Health Dept • Niramaya & Nidan",
            programsOrServices = listOf("NH-16 Highway First Aid", "Safe Institutional Delivery", "Immunization", "Fever & Malaria Clinic"),
            highlights = "Network of block CHCs providing free medicines, diagnostics, and 108 ambulance stabilization.",
            phone = "108",
            latitude = 21.5295,
            longitude = 86.8745
        )
    )

    fun getAllEntries(): List<DistrictDirectoryEntry> {
        val tourismTemples = BalasoreRepository.hotspots
            .filter { it.category.equals("Temples", ignoreCase = true) }
            .map { spot ->
                DistrictDirectoryEntry(
                    id = "tpl_${spot.id}",
                    name = spot.name,
                    odiaName = spot.odiaName,
                    category = DirectoryEntityCategory.TEMPLES,
                    subType = spot.category,
                    blockOrArea = spot.location,
                    address = "${spot.location}, Balasore District, Odisha",
                    pinCode = "756001",
                    timingsOrHours = spot.effectiveOperatingHours,
                    affiliationOrAuthority = "Balasore Spiritual Heritage Circuit",
                    programsOrServices = listOf("Daily Darshan & Aarti", "Prasad / Bhog", "Festival Celebrations"),
                    highlights = spot.effectiveDetailedDescription,
                    latitude = spot.latitude,
                    longitude = spot.longitude
                )
            }

        val hospitalsFromRepo = HealthcareRepository.privateHospitalsList.map { h ->
            DistrictDirectoryEntry(
                id = h.id,
                name = h.name,
                odiaName = h.odiaName,
                category = DirectoryEntityCategory.HOSPITALS,
                subType = h.category,
                blockOrArea = h.landmark,
                address = h.address,
                pinCode = "756001",
                timingsOrHours = if (h.is24x7Emergency) "24x7 Emergency • OPD ${h.opdTimings}" else h.opdTimings,
                affiliationOrAuthority = h.acceptedSchemes.joinToString(" • "),
                programsOrServices = h.specialtiesAvailable + "${h.totalBeds} Beds (${h.icuBedsCount} ICU)",
                highlights = "Doctors: ${h.keySurgeonsAndDoctors.joinToString(", ")}",
                phone = h.emergencyPhone,
                latitude = h.latitude,
                longitude = h.longitude
            )
        }

        val clinicsFromRepo = HealthcareRepository.polyclinicsList.map { c ->
            DistrictDirectoryEntry(
                id = c.id,
                name = c.name,
                odiaName = c.odiaName,
                category = DirectoryEntityCategory.CLINICS,
                subType = c.category,
                blockOrArea = c.landmark,
                address = c.address,
                pinCode = "756001",
                timingsOrHours = c.openHours,
                affiliationOrAuthority = "Specialist OPD & Diagnostic Clinic",
                programsOrServices = c.facilities + c.visitingSpecialistsList,
                highlights = "Sample Collection: ${c.sampleCollectionTimings}",
                phone = c.phone,
                latitude = c.latitude,
                longitude = c.longitude
            )
        } + HealthcareRepository.doctorsList.map { d ->
            DistrictDirectoryEntry(
                id = "clinic_${d.id}",
                name = "${d.chamberName} (${d.name})",
                odiaName = d.odiaName,
                category = DirectoryEntityCategory.CLINICS,
                subType = "${d.specialty} Specialist Clinic",
                blockOrArea = d.affiliationHospital,
                address = d.chamberAddress,
                pinCode = "756001",
                timingsOrHours = d.opdTimings,
                affiliationOrAuthority = "${d.qualification} • ${d.experienceYears} yrs exp.",
                programsOrServices = listOf(d.specialty, "Consultation Fee ₹${d.consultationFee}", d.affiliationHospital),
                highlights = HealthcareRepository.getDoctorDailyStatus(d),
                phone = d.phone,
                latitude = d.latitude,
                longitude = d.longitude
            )
        }

        val pathologyFromRepo = HealthcareRepository.pathologyLabsList.map { p ->
            DistrictDirectoryEntry(
                id = p.id,
                name = p.name,
                odiaName = p.odiaName,
                category = DirectoryEntityCategory.PATHOLOGY,
                subType = if (p.homeSampleCollectionAvailable) "NABL Pathology • Home Pickup" else "24x7 Clinical Pathology",
                blockOrArea = p.landmark,
                address = p.address,
                pinCode = "756001",
                timingsOrHours = "${p.openingHours} (Fasting: ${p.fastingCollectionHours})",
                affiliationOrAuthority = p.accreditation,
                programsOrServices = p.popularPackages.map { "${it.name} (${it.estimatedPrice})" },
                highlights = p.popularPackages.joinToString(" | ") { "${it.name}: ${it.description}" },
                phone = p.phone,
                latitude = p.latitude,
                longitude = p.longitude
            )
        }

        return (
            schoolsList +
                collegesAndUniversitiesList +
                engineeringList +
                medicalCollegesList +
                anganwadiIcdsList +
                tourismTemples +
                additionalTemplesList +
                hospitalsFromRepo +
                blockChcHospitalsExtra +
                clinicsFromRepo +
                pathologyFromRepo +
                BalasoreCommerceGovFoodCatalog.allAdditionalEntries +
                BalasoreHotelsLodgingCatalog.hotelsLodgesResortsList
            ).distinctBy { it.id }
    }

    fun filterEntries(
        category: DirectoryEntityCategory? = null,
        query: String = ""
    ): List<DistrictDirectoryEntry> {
        val q = query.trim()
        return getAllEntries().filter { entry ->
            val matchesCat = category == null || entry.category == category
            val matchesQuery = q.isEmpty() ||
                entry.name.contains(q, ignoreCase = true) ||
                entry.odiaName.contains(q, ignoreCase = true) ||
                entry.subType.contains(q, ignoreCase = true) ||
                entry.blockOrArea.contains(q, ignoreCase = true) ||
                entry.address.contains(q, ignoreCase = true) ||
                entry.affiliationOrAuthority.contains(q, ignoreCase = true) ||
                entry.highlights.contains(q, ignoreCase = true) ||
                entry.programsOrServices.any { it.contains(q, ignoreCase = true) }
            matchesCat && matchesQuery
        }
    }

    fun getCategoryCounts(): Map<DirectoryEntityCategory, Int> {
        val all = getAllEntries()
        return DirectoryEntityCategory.entries.associateWith { cat ->
            all.count { it.category == cat }
        }
    }
}
