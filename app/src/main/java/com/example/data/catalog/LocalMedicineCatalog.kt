package com.example.data.catalog

import com.example.data.model.MedicineLookupResult
import java.time.YearMonth

data class CatalogMedicine(
    val name: String,
    val genericName: String,
    val strength: String,
    val dosageForm: String,
    val manufacturer: String,
    val activeIngredients: String,
    val category: String,
    val aliases: List<String> = emptyList(),
    val barcodes: List<String> = emptyList()
) {
    fun toLookupResult(barcode: String = "NO-BARCODE", detectedExpiryIso: String? = null): MedicineLookupResult {
        return MedicineLookupResult(
            found = true,
            barcode = barcode,
            name = name,
            genericName = genericName,
            manufacturer = manufacturer,
            dosageForm = dosageForm,
            strength = strength,
            activeIngredients = activeIngredients,
            purposeOrRoute = category,
            lookupSource = "Doselyn Catalog",
            detectedExpiryIso = detectedExpiryIso
        )
    }
}

object LocalMedicineCatalog {

    val medicines: List<CatalogMedicine> = listOf(
        // Analgesics, Antipyretics & Anti-inflammatory
        CatalogMedicine("Dolo 650", "Paracetamol (Acetaminophen)", "650 mg", "Tablet", "Micro Labs", "Paracetamol 650 mg", "Pain & Fever", listOf("dolo", "dolo650", "dolo-650"), listOf("8906000010650")),
        CatalogMedicine("Crocin Advance", "Paracetamol", "500 mg", "Tablet", "Haleon / GSK", "Paracetamol 500 mg", "Pain & Fever", listOf("crocin", "crocin 500")),
        CatalogMedicine("Calpol 500", "Paracetamol", "500 mg", "Tablet", "GSK", "Paracetamol 500 mg", "Pain & Fever", listOf("calpol")),
        CatalogMedicine("Calpol 250 Syrup", "Paracetamol", "250 mg/5ml", "Oral Suspension", "GSK", "Paracetamol 250 mg", "Pediatric Fever", listOf("calpol syrup")),
        CatalogMedicine("Tylenol Extra Strength", "Acetaminophen", "500 mg", "Caplet", "Kenvue", "Acetaminophen 500 mg", "Pain & Fever", listOf("tylenol"), listOf("0300450449094", "300450449094")),
        CatalogMedicine("Advil", "Ibuprofen", "200 mg", "Tablet", "Haleon", "Ibuprofen 200 mg", "NSAID Pain Relief", listOf("advil"), listOf("0305730150209", "305730150209")),
        CatalogMedicine("Motrin IB", "Ibuprofen", "200 mg", "Caplet", "Kenvue", "Ibuprofen 200 mg", "NSAID Pain Relief", listOf("motrin")),
        CatalogMedicine("Brufen 400", "Ibuprofen", "400 mg", "Tablet", "Abbott", "Ibuprofen 400 mg", "Pain & Inflammation", listOf("brufen")),
        CatalogMedicine("Combiflam", "Ibuprofen + Paracetamol", "400 mg / 325 mg", "Tablet", "Sanofi", "Ibuprofen 400 mg, Paracetamol 325 mg", "Pain & Inflammation", listOf("combiflam")),
        CatalogMedicine("Saridon", "Propyphenazone + Paracetamol + Caffeine", "150/250/50 mg", "Tablet", "Bayer", "Propyphenazone, Paracetamol, Caffeine", "Headache Relief", listOf("saridon")),
        CatalogMedicine("Disprin", "Aspirin", "325 mg", "Effervescent Tablet", "Reckitt", "Acetylsalicylic Acid 325 mg", "Pain & Fever", listOf("disprin")),
        CatalogMedicine("Bayer Aspirin", "Aspirin", "325 mg", "Tablet", "Bayer", "Aspirin 325 mg", "Pain & Cardiac", listOf("aspirin"), listOf("0312843534302")),
        CatalogMedicine("Ecosprin 75", "Aspirin", "75 mg", "Delayed-Release Tablet", "USV", "Aspirin 75 mg", "Antiplatelet", listOf("ecosprin", "ecosprin 75")),
        CatalogMedicine("Voveran SR 100", "Diclofenac Sodium", "100 mg", "Tablet", "Novartis", "Diclofenac Sodium 100 mg", "Joint & Muscle Pain", listOf("voveran", "diclofenac")),
        CatalogMedicine("Zerodol-P", "Aceclofenac + Paracetamol", "100 mg / 325 mg", "Tablet", "Ipca", "Aceclofenac 100 mg, Paracetamol 325 mg", "Pain & Inflammation", listOf("zerodol", "zerodol p")),
        CatalogMedicine("Zerodol-SP", "Aceclofenac + Paracetamol + Serratiopeptidase", "100/325/15 mg", "Tablet", "Ipca", "Aceclofenac, Paracetamol, Serratiopeptidase", "Pain & Swelling", listOf("zerodol sp")),
        CatalogMedicine("Meftal-Spas", "Mefenamic Acid + Dicyclomine", "250 mg / 10 mg", "Tablet", "Blue Cross", "Mefenamic Acid, Dicyclomine", "Abdominal Cramps", listOf("meftal", "meftal spas")),
        CatalogMedicine("Naproxen Sodium (Aleve)", "Naproxen Sodium", "220 mg", "Caplet", "Bayer", "Naproxen Sodium 220 mg", "NSAID Pain Relief", listOf("aleve", "naproxen")),
        CatalogMedicine("Ultracet", "Tramadol + Acetaminophen", "37.5 mg / 325 mg", "Tablet", "Janssen", "Tramadol, Acetaminophen", "Moderate Pain", listOf("ultracet")),

        // Gastric, Acidity & Digestive
        CatalogMedicine("Pan-D", "Pantoprazole + Domperidone", "40 mg / 30 mg", "Capsule", "Alkem", "Pantoprazole 40 mg, Domperidone 30 mg", "Acidity & Reflux", listOf("pan d", "pan-d")),
        CatalogMedicine("Pan 40", "Pantoprazole", "40 mg", "Tablet", "Alkem", "Pantoprazole 40 mg", "Acidity & Ulcer", listOf("pan40", "pantoprazole")),
        CatalogMedicine("Pantocid", "Pantoprazole", "40 mg", "Tablet", "Sun Pharma", "Pantoprazole 40 mg", "Acidity & GERD", listOf("pantocid")),
        CatalogMedicine("Pantocid DSR", "Pantoprazole + Domperidone", "40 mg / 30 mg", "Capsule", "Sun Pharma", "Pantoprazole, Domperidone", "Acid Reflux", listOf("pantocid dsr")),
        CatalogMedicine("Omez", "Omeprazole", "20 mg", "Capsule", "Dr. Reddy's", "Omeprazole 20 mg", "Acidity & GERD", listOf("omez", "omeprazole")),
        CatalogMedicine("Prilosec OTC", "Omeprazole", "20 mg", "Delayed-Release Tablet", "P&G", "Omeprazole Magnesium 20 mg", "Heartburn", listOf("prilosec")),
        CatalogMedicine("Razo-D", "Rabeprazole + Domperidone", "20 mg / 30 mg", "Capsule", "Dr. Reddy's", "Rabeprazole, Domperidone", "GERD & Nausea", listOf("razo d", "razo-d")),
        CatalogMedicine("Rantac 150", "Ranitidine / Famotidine", "150 mg", "Tablet", "J.B. Chemicals", "H2 Blocker", "Acidity", listOf("rantac")),
        CatalogMedicine("Pepcid AC", "Famotidine", "20 mg", "Tablet", "Kenvue", "Famotidine 20 mg", "Heartburn Relief", listOf("pepcid", "famotidine")),
        CatalogMedicine("Digene", "Magnesium Hydroxide + Simethicone", "Liquid / Chewable", "Antacid", "Abbott", "Antacid + Antiflatulent", "Indigestion & Gas", listOf("digene")),
        CatalogMedicine("Gelusil", "Aluminium Hydroxide + Magnesium + Simethicone", "Chewable / Liquid", "Antacid", "Pfizer", "Antacid + Simethicone", "Acidity & Bloating", listOf("gelusil")),
        CatalogMedicine("ENO", "Sodium Bicarbonate + Citric Acid", "5 g", "Effervescent Powder", "Haleon", "Sodium Bicarbonate, Citric Acid", "Fast Acidity Relief", listOf("eno")),
        CatalogMedicine("Ondem-MD 4", "Ondansetron", "4 mg", "Orally Disintegrating Tablet", "Alkem", "Ondansetron 4 mg", "Nausea & Vomiting", listOf("ondem", "ondansetron")),
        CatalogMedicine("Domstal", "Domperidone", "10 mg", "Tablet", "Torrent", "Domperidone 10 mg", "Nausea & Motility", listOf("domstal")),
        CatalogMedicine("Eldoper / Imodium", "Loperamide", "2 mg", "Capsule", "Micro Labs / Kenvue", "Loperamide 2 mg", "Diarrhea Relief", listOf("imodium", "loperamide", "eldoper")),
        CatalogMedicine("Enterogermina", "Bacillus clausii", "2 Billion Spores / 5ml", "Oral Suspension", "Sanofi", "Bacillus clausii", "Gut Probiotic", listOf("enterogermina")),
        CatalogMedicine("Electral ORS", "Oral Rehydration Salts", "21.8 g", "Powder Sachet", "FDC", "Sodium Chloride, Potassium Chloride, Dextrose", "Rehydration", listOf("electral", "ors")),
        CatalogMedicine("Dulcolax", "Bisacodyl", "5 mg", "Tablet", "Sanofi", "Bisacodyl 5 mg", "Constipation Relief", listOf("dulcolax")),
        CatalogMedicine("Cremaffin", "Liquid Paraffin + Milk of Magnesia", "Oral Emulsion", "Syrup", "Abbott", "Liquid Paraffin, Magnesium Hydroxide", "Laxative", listOf("cremaffin")),

        // Allergy, Cold, Cough & Respiratory
        CatalogMedicine("Cetrizine / Okacet", "Cetirizine", "10 mg", "Tablet", "Cipla", "Cetirizine Hydrochloride 10 mg", "Allergy Relief", listOf("cetirizine", "cetrizine", "okacet", "cetzine")),
        CatalogMedicine("Zyrtec", "Cetirizine", "10 mg", "Tablet", "Kenvue", "Cetirizine HCl 10 mg", "24h Allergy Relief", listOf("zyrtec")),
        CatalogMedicine("Allegra 120", "Fexofenadine", "120 mg", "Tablet", "Sanofi", "Fexofenadine HCl 120 mg", "Non-Drowsy Allergy", listOf("allegra", "fexofenadine")),
        CatalogMedicine("Allegra 180", "Fexofenadine", "180 mg", "Tablet", "Sanofi", "Fexofenadine HCl 180 mg", "Urticaria & Allergy", listOf("allegra 180")),
        CatalogMedicine("Claritin", "Loratadine", "10 mg", "Tablet", "Bayer", "Loratadine 10 mg", "Non-Drowsy Allergy", listOf("claritin", "loratadine")),
        CatalogMedicine("Montair LC", "Montelukast + Levocetirizine", "10 mg / 5 mg", "Tablet", "Cipla", "Montelukast 10 mg, Levocetirizine 5 mg", "Allergic Rhinitis & Asthma", listOf("montair", "montair lc")),
        CatalogMedicine("Montek LC", "Montelukast + Levocetirizine", "10 mg / 5 mg", "Tablet", "Sun Pharma", "Montelukast, Levocetirizine", "Allergy & Sinus", listOf("montek", "montek lc")),
        CatalogMedicine("1-AL / Levocet", "Levocetirizine", "5 mg", "Tablet", "FDC / Hetero", "Levocetirizine 5 mg", "Allergy Relief", listOf("levocetirizine", "1-al")),
        CatalogMedicine("Avil 25", "Pheniramine Maleate", "25 mg", "Tablet", "Sanofi", "Pheniramine 25 mg", "Allergy & Itching", listOf("avil")),
        CatalogMedicine("Benadryl Cough Syrup", "Diphenhydramine + Ammonium Chloride", "100 ml", "Syrup", "Kenvue", "Diphenhydramine, Ammonium Chloride", "Cough & Throat", listOf("benadryl")),
        CatalogMedicine("Benadryl Allergy", "Diphenhydramine HCl", "25 mg", "Caplet", "Kenvue", "Diphenhydramine HCl 25 mg", "Allergy & Sleep", listOf("benadryl allergy")),
        CatalogMedicine("Ascoril LS", "Levosalbutamol + Ambroxol + Guaifenesin", "100 ml", "Syrup", "Glenmark", "Levosalbutamol, Ambroxol, Guaifenesin", "Wet Cough & Mucus", listOf("ascoril", "ascoril ls")),
        CatalogMedicine("Ascoril D Plus", "Dextromethorphan + Phenylephrine + Chlorpheniramine", "100 ml", "Syrup", "Glenmark", "Dextromethorphan, Phenylephrine, CPM", "Dry Cough", listOf("ascoril d")),
        CatalogMedicine("Sinarest", "Paracetamol + Phenylephrine + Chlorpheniramine", "500/10/2 mg", "Tablet", "Centaur", "Paracetamol, Phenylephrine, CPM", "Cold & Nasal Congestion", listOf("sinarest")),
        CatalogMedicine("Cheston Cold", "Cetirizine + Phenylephrine + Paracetamol", "5/10/325 mg", "Tablet", "Cipla", "Cetirizine, Phenylephrine, Paracetamol", "Cold & Flu", listOf("cheston")),
        CatalogMedicine("D-Cold Total", "Paracetamol + Phenylephrine + Caffeine", "Tablet", "Tablet", "Reckitt", "Paracetamol, Phenylephrine, Caffeine", "Cold & Headache", listOf("d-cold", "dcold")),
        CatalogMedicine("Otrivin Oxy", "Oxymetazoline", "0.05%", "Nasal Spray", "Haleon", "Oxymetazoline HCl 0.05%", "Nasal Congestion", listOf("otrivin", "nasivion")),
        CatalogMedicine("Asthalin Inhaler", "Salbutamol (Albuterol)", "100 mcg", "Metered Dose Inhaler", "Cipla", "Salbutamol Sulphate 100 mcg", "Bronchodilator / Asthma", listOf("asthalin", "albuterol", "ventolin")),
        CatalogMedicine("Budecort Inhaler", "Budesonide", "200 mcg", "Inhaler", "Cipla", "Budesonide 200 mcg", "Asthma Maintenance", listOf("budecort")),
        CatalogMedicine("Foracort 200", "Budesonide + Formoterol", "200 mcg / 6 mcg", "Inhaler / Rotacaps", "Cipla", "Budesonide, Formoterol", "Asthma & COPD", listOf("foracort")),

        // Antibiotics & Antimicrobials
        CatalogMedicine("Augmentin 625 Duo", "Amoxicillin + Clavulanic Acid", "500 mg / 125 mg", "Tablet", "GSK", "Amoxicillin 500 mg, Clavulanic Acid 125 mg", "Broad-Spectrum Antibiotic", listOf("augmentin", "augmentin 625")),
        CatalogMedicine("Moxikind-CV 625", "Amoxicillin + Clavulanic Acid", "500 mg / 125 mg", "Tablet", "Mankind", "Amoxicillin, Clavulanic Acid", "Antibiotic", listOf("moxikind", "clavam")),
        CatalogMedicine("Amoxil / Amoxicillin 500", "Amoxicillin", "500 mg", "Capsule", "Various", "Amoxicillin 500 mg", "Penicillin Antibiotic", listOf("amoxicillin", "mox 500")),
        CatalogMedicine("Azithral 500", "Azithromycin", "500 mg", "Tablet", "Alembic", "Azithromycin 500 mg", "Macrolide Antibiotic", listOf("azithral", "azithromycin", "azee 500")),
        CatalogMedicine("Zithromax", "Azithromycin", "250 mg", "Tablet", "Pfizer", "Azithromycin 250 mg", "Macrolide Antibiotic", listOf("zithromax", "z-pak")),
        CatalogMedicine("Ciplox 500", "Ciprofloxacin", "500 mg", "Tablet", "Cipla", "Ciprofloxacin 500 mg", "Fluoroquinolone Antibiotic", listOf("ciplox", "ciprofloxacin")),
        CatalogMedicine("Taxim-O 200", "Cefixime", "200 mg", "Tablet", "Alkem", "Cefixime 200 mg", "Cephalosporin Antibiotic", listOf("taxim", "cefixime", "zifi 200")),
        CatalogMedicine("Monocef-O 200", "Cefpodoxime Proxetil", "200 mg", "Tablet", "Aristo", "Cefpodoxime 200 mg", "Cephalosporin Antibiotic", listOf("monocef", "cefpodoxime")),
        CatalogMedicine("Doxy-1 L-DR", "Doxycycline + Lactic Acid Bacillus", "100 mg", "Capsule", "USV", "Doxycycline 100 mg", "Tetracycline Antibiotic", listOf("doxycycline", "doxt")),
        CatalogMedicine("Norflox-TZ", "Norfloxacin + Tinidazole", "400 mg / 600 mg", "Tablet", "Cipla", "Norfloxacin, Tinidazole", "GI Infection", listOf("norflox", "norflox tz")),
        CatalogMedicine("Flagyl 400", "Metronidazole", "400 mg", "Tablet", "Abbott", "Metronidazole 400 mg", "Antiprotozoal / Antibiotic", listOf("flagyl", "metronidazole")),
        CatalogMedicine("Oflox-OZ", "Ofloxacin + Ornidazole", "200 mg / 500 mg", "Tablet", "Cipla", "Ofloxacin, Ornidazole", "GI / Bacterial Infection", listOf("oflox", "ornidazole")),
        CatalogMedicine("Fluconazole 150 (Forcan)", "Fluconazole", "150 mg", "Tablet", "Cipla", "Fluconazole 150 mg", "Antifungal", listOf("forcan", "fluconazole", "zocon")),
        CatalogMedicine("Albendazole 400 (Zentel)", "Albendazole", "400 mg", "Tablet", "GSK", "Albendazole 400 mg", "Anthelmintic", listOf("zentel", "albendazole", "bandy")),

        // Diabetes, Blood Pressure, Cardiac & Cholesterol
        CatalogMedicine("Glycomet 500", "Metformin", "500 mg", "Tablet", "USV", "Metformin HCl 500 mg", "Type 2 Diabetes", listOf("glycomet", "metformin")),
        CatalogMedicine("Glycomet-GP 1", "Glimepiride + Metformin", "1 mg / 500 mg", "Tablet", "USV", "Glimepiride 1 mg, Metformin 500 mg", "Type 2 Diabetes", listOf("glycomet gp")),
        CatalogMedicine("Glucophage", "Metformin", "500 mg", "Tablet", "Merck", "Metformin HCl 500 mg", "Type 2 Diabetes", listOf("glucophage")),
        CatalogMedicine("Galvus Met", "Vildagliptin + Metformin", "50 mg / 500 mg", "Tablet", "Novartis", "Vildagliptin, Metformin", "Type 2 Diabetes", listOf("galvus")),
        CatalogMedicine("Janumet", "Sitagliptin + Metformin", "50 mg / 500 mg", "Tablet", "MSD", "Sitagliptin, Metformin", "Type 2 Diabetes", listOf("janumet")),
        CatalogMedicine("Telma 40", "Telmisartan", "40 mg", "Tablet", "Glenmark", "Telmisartan 40 mg", "Hypertension (BP)", listOf("telma", "telmisartan")),
        CatalogMedicine("Telma-H", "Telmisartan + Hydrochlorothiazide", "40 mg / 12.5 mg", "Tablet", "Glenmark", "Telmisartan, HCTZ", "Hypertension (BP)", listOf("telma h")),
        CatalogMedicine("Telma-AM", "Telmisartan + Amlodipine", "40 mg / 5 mg", "Tablet", "Glenmark", "Telmisartan, Amlodipine", "Hypertension (BP)", listOf("telma am")),
        CatalogMedicine("Amlokind-AT", "Amlodipine + Atenolol", "5 mg / 50 mg", "Tablet", "Mankind", "Amlodipine, Atenolol", "Hypertension", listOf("amlokind", "amlodipine")),
        CatalogMedicine("Stamlo 5", "Amlodipine", "5 mg", "Tablet", "Dr. Reddy's", "Amlodipine Besilate 5 mg", "Hypertension", listOf("stamlo")),
        CatalogMedicine("Lisinopril 10", "Lisinopril", "10 mg", "Tablet", "Various", "Lisinopril 10 mg", "ACE Inhibitor (BP)", listOf("lisinopril", "zestril")),
        CatalogMedicine("Losartan 50 (Losar)", "Losartan Potassium", "50 mg", "Tablet", "Unichem", "Losartan 50 mg", "Hypertension", listOf("losar", "losartan")),
        CatalogMedicine("Metoprolol XL (Betaloc)", "Metoprolol Succinate", "25 mg", "Extended-Release Tablet", "AstraZeneca", "Metoprolol 25 mg", "Beta Blocker", listOf("betaloc", "metoprolol", "met xl")),
        CatalogMedicine("Atorva 10", "Atorvastatin", "10 mg", "Tablet", "Zydus", "Atorvastatin 10 mg", "Cholesterol", listOf("atorva", "atorvastatin", "lipitor")),
        CatalogMedicine("Atorva 20", "Atorvastatin", "20 mg", "Tablet", "Zydus", "Atorvastatin 20 mg", "Cholesterol", listOf("atorva 20")),
        CatalogMedicine("Rosuvas 10", "Rosuvastatin", "10 mg", "Tablet", "Sun Pharma", "Rosuvastatin 10 mg", "Cholesterol", listOf("rosuvas", "rosuvastatin", "crestor")),
        CatalogMedicine("Clopitab 75", "Clopidogrel", "75 mg", "Tablet", "Lupin", "Clopidogrel 75 mg", "Antiplatelet", listOf("clopitab", "clopidogrel", "plavix")),

        // Thyroid & Endocrine
        CatalogMedicine("Thyronorm 50", "Levothyroxine Sodium", "50 mcg", "Tablet", "Abbott", "Levothyroxine 50 mcg", "Hypothyroidism", listOf("thyronorm", "levothyroxine", "eltroxin", "synthroid")),
        CatalogMedicine("Thyronorm 25", "Levothyroxine Sodium", "25 mcg", "Tablet", "Abbott", "Levothyroxine 25 mcg", "Hypothyroidism", listOf("thyronorm 25")),
        CatalogMedicine("Thyronorm 100", "Levothyroxine Sodium", "100 mcg", "Tablet", "Abbott", "Levothyroxine 100 mcg", "Hypothyroidism", listOf("thyronorm 100")),

        // Vitamins, Minerals & Supplements
        CatalogMedicine("Shelcal 500", "Calcium + Vitamin D3", "500 mg / 250 IU", "Tablet", "Torrent", "Elemental Calcium, Cholecalciferol", "Bone Supplement", listOf("shelcal", "shelcal 500")),
        CatalogMedicine("Becosules", "Vitamin B-Complex + Vitamin C", "Capsule", "Capsule", "Pfizer", "B Vitamins, Vitamin C", "Multivitamin", listOf("becosules")),
        CatalogMedicine("Neurobion Forte", "Vitamin B1 + B6 + B12", "Tablet", "Tablet", "P&G Health", "Thiamine, Pyridoxine, Cyanocobalamin", "Nerve & B12 Supplement", listOf("neurobion")),
        CatalogMedicine("Limcee", "Vitamin C (Ascorbic Acid)", "500 mg", "Chewable Tablet", "Abbott", "Ascorbic Acid 500 mg", "Immunity Supplement", listOf("limcee", "vitamin c")),
        CatalogMedicine("Zincovit", "Multivitamin + Multimineral + Zinc", "Tablet", "Tablet", "Apex", "Zinc, Vitamins A/B/C/D/E", "Nutritional Supplement", listOf("zincovit")),
        CatalogMedicine("Uprise-D3 60K", "Cholecalciferol (Vitamin D3)", "60,000 IU", "Softgel Capsule", "Alkem", "Vitamin D3 60000 IU", "Vitamin D Supplement", listOf("uprise d3", "d-rise", "calcirol")),
        CatalogMedicine("Evion 400", "Vitamin E (Tocopheryl Acetate)", "400 mg", "Softgel Capsule", "P&G Health", "Vitamin E 400 mg", "Antioxidant Supplement", listOf("evion", "evion 400")),
        CatalogMedicine("Orofer-XT", "Ferrous Ascorbate + Folic Acid", "100 mg / 1.5 mg", "Tablet", "Emcure", "Iron, Folic Acid", "Iron & Hemoglobin", listOf("orofer", "autrin", "dexorange")),
        CatalogMedicine("Folvite", "Folic Acid", "5 mg", "Tablet", "Pfizer", "Folic Acid 5 mg", "Folate Supplement", listOf("folvite", "folic acid")),
        CatalogMedicine("Revital H", "Multivitamin + Ginseng + Minerals", "Capsule", "Capsule", "Sun Pharma", "Ginseng, Vitamins, Minerals", "Daily Vitality", listOf("revital")),

        // Topical, Eye, Ear & First Aid
        CatalogMedicine("Betadine", "Povidone-Iodine", "5% / 10%", "Ointment / Solution", "Win-Medicare", "Povidone-Iodine", "Antiseptic First Aid", listOf("betadine")),
        CatalogMedicine("Soframycin", "Framycetin Sulphate", "1% w/w", "Skin Cream", "Sanofi", "Framycetin 1%", "Topical Antibiotic", listOf("soframycin")),
        CatalogMedicine("Volini Gel", "Diclofenac + Methyl Salicylate + Menthol", "30 g / 75 g", "Topical Gel", "Sun Pharma", "Diclofenac Diethylamine", "Pain Relief Gel", listOf("volini", "moov")),
        CatalogMedicine("Candid-B Cream", "Clotrimazole + Beclometasone", "1% / 0.025%", "Cream", "Glenmark", "Clotrimazole, Beclometasone", "Antifungal Skin Cream", listOf("candid", "candid b")),
        CatalogMedicine("Mupirocin (T-Bact)", "Mupirocin", "2% w/w", "Ointment", "GSK", "Mupirocin 2%", "Topical Antibiotic", listOf("t-bact", "mupirocin")),
        CatalogMedicine("Ciplox Eye/Ear Drops", "Ciprofloxacin", "0.3% w/v", "Drops", "Cipla", "Ciprofloxacin 0.3%", "Eye/Ear Antibiotic", listOf("ciplox drops")),
        CatalogMedicine("Refresh Tears", "Carboxymethylcellulose", "0.5%", "Eye Drops", "Allergan", "Carboxymethylcellulose 0.5%", "Lubricant Eye Drops", listOf("refresh tears")),
        CatalogMedicine("Systane Ultra", "Polyethylene Glycol + Propylene Glycol", "10 ml", "Eye Drops", "Alcon", "Lubricant Eye Drops", "Dry Eye Relief", listOf("systane")),

        // Mental Health, Sleep & Neurology (Common Rx)
        CatalogMedicine("Melatonin 3mg", "Melatonin", "3 mg", "Tablet", "Various", "Melatonin 3 mg", "Sleep Support", listOf("melatonin")),
        CatalogMedicine("Vertin 16", "Betahistine", "16 mg", "Tablet", "Abbott", "Betahistine 16 mg", "Vertigo & Dizziness", listOf("vertin", "betahistine")),
        CatalogMedicine("Gabapin NT", "Gabapentin + Nortriptyline", "400 mg / 10 mg", "Tablet", "Intas", "Gabapentin, Nortriptyline", "Nerve Pain", listOf("gabapin", "gabapentin"))
    )

    fun findByBarcode(rawBarcode: String): CatalogMedicine? {
        val clean = rawBarcode.trim()
        if (clean.isEmpty()) return null
        return medicines.firstOrNull { med ->
            med.barcodes.any { it.equals(clean, ignoreCase = true) }
        }
    }

    fun searchByName(query: String, limit: Int = 15): List<CatalogMedicine> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return medicines.take(limit)
        return medicines
            .mapNotNull { med ->
                val nameLower = med.name.lowercase()
                val genericLower = med.genericName.lowercase()
                val score = when {
                    nameLower == q || med.aliases.any { it == q } -> 100
                    nameLower.startsWith(q) -> 80
                    genericLower.startsWith(q) -> 70
                    nameLower.contains(q) -> 60
                    med.aliases.any { it.contains(q) } -> 55
                    genericLower.contains(q) -> 50
                    med.category.lowercase().contains(q) -> 30
                    else -> 0
                }
                if (score > 0) score to med else null
            }
            .sortedByDescending { it.first }
            .take(limit)
            .map { it.second }
    }

    fun matchFromOcrLines(lines: List<String>): CatalogMedicine? {
        if (lines.isEmpty()) return null
        val joined = lines.joinToString(" ").lowercase()
        var bestScore = 0
        var bestMed: CatalogMedicine? = null

        for (med in medicines) {
            val tokens = (listOf(med.name, med.genericName) + med.aliases)
                .map { it.lowercase().trim() }
                .filter { it.length >= 4 }

            var score = 0
            for (token in tokens) {
                if (joined.contains(token)) {
                    score = maxOf(score, token.length * 10)
                } else {
                    val primaryWord = token.split(" ", "-", "/").firstOrNull().orEmpty()
                    if (primaryWord.length >= 5 && joined.contains(primaryWord)) {
                        score = maxOf(score, primaryWord.length * 6)
                    }
                }
            }
            if (score > bestScore) {
                bestScore = score
                bestMed = med
            }
        }
        return if (bestScore >= 30) bestMed else null
    }

    fun extractBestMedicineNameCandidate(lines: List<String>): String? {
        val ignoreKeywords = listOf(
            "exp", "mfg", "batch", "lot", "mrp", "rs.", "inr", "usd",
            "store", "keep", "children", "dosage", "tablet", "capsule",
            "composition", "each", "contains", "warning", "schedule"
        )
        return lines
            .map { it.trim() }
            .firstOrNull { line ->
                val lower = line.lowercase()
                line.length in 3..42 &&
                    line.any { it.isLetter() } &&
                    ignoreKeywords.none { lower.contains(it) } &&
                    !lower.matches(Regex("""^[0-9/\-.\s:]+$"""))
            }
    }

    fun extractExpiryDateFromText(text: String): String? {
        val normalized = text.uppercase().replace("\n", " ")

        // 1. YYYY-MM-DD or YYYY/MM/DD
        Regex("""\b(20[2-3][0-9])[-/](0[1-9]|1[0-2])[-/](0[1-9]|[12][0-9]|3[01])\b""")
            .find(normalized)
            ?.let { m ->
                val y = m.groupValues[1].toInt()
                val mo = m.groupValues[2].toInt()
                val d = m.groupValues[3].toInt()
                return runCatching { YearMonth.of(y, mo).atDay(d).toString() }.getOrNull()
            }

        // 2. DD/MM/YYYY or DD-MM-YYYY
        Regex("""\b(0?[1-9]|[12][0-9]|3[01])[-/](0?[1-9]|1[0-2])[-/](20[2-3][0-9])\b""")
            .find(normalized)
            ?.let { m ->
                val d = m.groupValues[1].toInt()
                val mo = m.groupValues[2].toInt()
                val y = m.groupValues[3].toInt()
                return runCatching { YearMonth.of(y, mo).atDay(d).toString() }.getOrNull()
            }

        // 3. Month Name + Year (e.g. AUG 2027, SEP-26, DEC/2028)
        val months = mapOf(
            "JAN" to 1, "FEB" to 2, "MAR" to 3, "APR" to 4,
            "MAY" to 5, "JUN" to 6, "JUL" to 7, "AUG" to 8,
            "SEP" to 9, "SEPT" to 9, "OCT" to 10, "NOV" to 11, "DEC" to 12
        )
        Regex("""\b(JAN|FEB|MAR|APR|MAY|JUN|JUL|AUG|SEPT|SEP|OCT|NOV|DEC)[.\s/-]*(20)?([2-3][0-9])\b""")
            .find(normalized)
            ?.let { m ->
                val mo = months[m.groupValues[1]] ?: return@let
                val y = 2000 + m.groupValues[3].toInt()
                val ym = YearMonth.of(y, mo)
                return ym.atEndOfMonth().toString()
            }

        // 4. EXP MM/YYYY or MM/YY (prioritize near EXP keyword, then fallback)
        Regex("""(?:EXP|EXPIRY|USE\s*BY|BB|BEST\s*BEFORE)[:.\s]*?(0?[1-9]|1[0-2])[-/.](20)?([2-3][0-9])\b""")
            .find(normalized)
            ?.let { m ->
                val mo = m.groupValues[1].toInt()
                val y = 2000 + m.groupValues[3].toInt()
                return YearMonth.of(y, mo).atEndOfMonth().toString()
            }

        Regex("""\b(0[1-9]|1[0-2])[-/](20[2-3][0-9]|[2-3][0-9])\b""")
            .find(normalized)
            ?.let { m ->
                val mo = m.groupValues[1].toInt()
                val yrStr = m.groupValues[2]
                val y = if (yrStr.length == 4) yrStr.toInt() else 2000 + yrStr.toInt()
                return YearMonth.of(y, mo).atEndOfMonth().toString()
            }

        return null
    }
}
