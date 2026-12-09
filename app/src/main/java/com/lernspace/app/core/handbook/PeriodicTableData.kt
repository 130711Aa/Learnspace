package com.lernspace.app.core.handbook

/**
 * Complete IUPAC 118-element Periodic Table dataset with standard 18-column grid coordinates.
 * Main table occupies gridRow 1..7, gridCol 1..18.
 * Lanthanides (57..71) occupy gridRow 9, gridCol 4..18.
 * Actinides (89..103) occupy gridRow 10, gridCol 4..18.
 */
object PeriodicTableData {

    private fun el(
        z: Int,
        sym: String,
        name: String,
        mass: String,
        cat: ElementCategory,
        grp: Int?,
        per: Int,
        blk: String,
        cfg: String,
        state: String,
        en: String,
        row: Int,
        col: Int,
        sum: String
    ) = PeriodicElement(
        atomicNumber = z,
        symbol = sym,
        name = name,
        atomicMass = mass,
        category = cat,
        group = grp,
        period = per,
        block = blk,
        electronConfig = cfg,
        standardState = state,
        electronegativity = en,
        gridRow = row,
        gridCol = col,
        summary = sum
    )

    val elements: List<PeriodicElement> = listOf(
        // Period 1
        el(1, "H", "Hydrogen", "1.008", ElementCategory.REACTIVE_NONMETAL, 1, 1, "s", "1s¹", "Gas", "2.20", 1, 1, "Lightest element and most abundant substance in the universe; forms water and organic compounds."),
        el(2, "He", "Helium", "4.0026", ElementCategory.NOBLE_GAS, 18, 1, "s", "1s²", "Gas", "—", 1, 18, "Inert noble gas with a full 1s shell; used in cryogenics, balloons, and shielding gas."),

        // Period 2
        el(3, "Li", "Lithium", "6.94", ElementCategory.ALKALI_METAL, 1, 2, "s", "[He] 2s¹", "Solid", "0.98", 2, 1, "Lightest solid metal; highly reactive and widely used in rechargeable Li-ion batteries."),
        el(4, "Be", "Beryllium", "9.0122", ElementCategory.ALKALINE_EARTH, 2, 2, "s", "[He] 2s²", "Solid", "1.57", 2, 2, "Stiff, lightweight alkaline earth metal transparent to X-rays; used in aerospace alloys."),
        el(5, "B", "Boron", "10.81", ElementCategory.METALLOID, 13, 2, "p", "[He] 2s² 2p¹", "Solid", "2.04", 2, 13, "Hard metalloid that forms borosilicate glass, semiconductors, and strong covalent networks."),
        el(6, "C", "Carbon", "12.011", ElementCategory.REACTIVE_NONMETAL, 14, 2, "p", "[He] 2s² 2p²", "Solid", "2.55", 2, 14, "Backbone of all organic chemistry and life; exhibits allotropes including diamond, graphite, and graphene."),
        el(7, "N", "Nitrogen", "14.007", ElementCategory.REACTIVE_NONMETAL, 15, 2, "p", "[He] 2s² 2p³", "Gas", "3.04", 2, 15, "Makes up ~78% of Earth's atmosphere as N₂; essential in amino acids, DNA, and fertilizers."),
        el(8, "O", "Oxygen", "15.999", ElementCategory.REACTIVE_NONMETAL, 16, 2, "p", "[He] 2s² 2p⁴", "Gas", "3.44", 2, 16, "Highly electronegative nonmetal (~21% of air); drives cellular respiration and combustion."),
        el(9, "F", "Fluorine", "18.998", ElementCategory.HALOGEN, 17, 2, "p", "[He] 2s² 2p⁵", "Gas", "3.98", 2, 17, "Most electronegative and chemically reactive element; used in PTFE polymers and toothpaste."),
        el(10, "Ne", "Neon", "20.180", ElementCategory.NOBLE_GAS, 18, 2, "p", "[He] 2s² 2p⁶", "Gas", "—", 2, 18, "Monatomic noble gas that emits a bright reddish-orange glow in high-voltage discharge tubes."),

        // Period 3
        el(11, "Na", "Sodium", "22.990", ElementCategory.ALKALI_METAL, 1, 3, "s", "[Ne] 3s¹", "Solid", "0.93", 3, 1, "Soft reactive alkali metal; Na⁺ is a vital electrolyte for nerve impulse transmission."),
        el(12, "Mg", "Magnesium", "24.305", ElementCategory.ALKALINE_EARTH, 2, 3, "s", "[Ne] 3s²", "Solid", "1.31", 3, 2, "Lightweight structural metal burning with a brilliant white flame; central atom in chlorophyll."),
        el(13, "Al", "Aluminum", "26.982", ElementCategory.POST_TRANSITION, 13, 3, "p", "[Ne] 3s² 3p¹", "Solid", "1.61", 3, 13, "Most abundant metal in Earth's crust; lightweight, corrosion-resistant via passive oxide layer."),
        el(14, "Si", "Silicon", "28.085", ElementCategory.METALLOID, 14, 3, "p", "[Ne] 3s² 3p²", "Solid", "1.90", 3, 14, "Primary semiconductor for microchips and solar cells; forms silicate minerals in rocks."),
        el(15, "P", "Phosphorus", "30.974", ElementCategory.REACTIVE_NONMETAL, 15, 3, "p", "[Ne] 3s² 3p³", "Solid", "2.19", 3, 15, "Exists in white, red, and black allotropes; essential in ATP, DNA/RNA backbones, and cell membranes."),
        el(16, "S", "Sulfur", "32.06", ElementCategory.REACTIVE_NONMETAL, 16, 3, "p", "[Ne] 3s² 3p⁴", "Solid", "2.58", 3, 16, "Bright yellow nonmetal used to make sulfuric acid, vulcanized rubber, and amino acids."),
        el(17, "Cl", "Chlorine", "35.45", ElementCategory.HALOGEN, 17, 3, "p", "[Ne] 3s² 3p⁵", "Gas", "3.16", 3, 17, "Yellow-green halogen gas used in water disinfection, PVC plastics, and table salt (NaCl)."),
        el(18, "Ar", "Argon", "39.948", ElementCategory.NOBLE_GAS, 18, 3, "p", "[Ne] 3s² 3p⁶", "Gas", "—", 3, 18, "Third most abundant gas in Earth's atmosphere (~0.93%); used for inert arc welding."),

        // Period 4
        el(19, "K", "Potassium", "39.098", ElementCategory.ALKALI_METAL, 1, 4, "s", "[Ar] 4s¹", "Solid", "0.82", 4, 1, "Reacts vigorously with water producing hydrogen; K⁺ regulates fluid balance and nerve signals."),
        el(20, "Ca", "Calcium", "40.078", ElementCategory.ALKALINE_EARTH, 2, 4, "s", "[Ar] 4s²", "Solid", "1.00", 4, 2, "Essential mineral for bones, teeth, muscle contraction, and cement/limestone chemistry."),
        el(21, "Sc", "Scandium", "44.956", ElementCategory.TRANSITION_METAL, 3, 4, "d", "[Ar] 3d¹ 4s²", "Solid", "1.36", 4, 3, "Silvery-white transition metal used in high-strength aluminum-scandium aerospace alloys."),
        el(22, "Ti", "Titanium", "47.867", ElementCategory.TRANSITION_METAL, 4, 4, "d", "[Ar] 3d² 4s²", "Solid", "1.54", 4, 4, "High strength-to-weight ratio, biocompatible, and corrosion-resistant; used in implants and aircraft."),
        el(23, "V", "Vanadium", "50.942", ElementCategory.TRANSITION_METAL, 5, 4, "d", "[Ar] 3d³ 4s²", "Solid", "1.63", 4, 5, "Transition metal with multiple vivid oxidation states (+2 to +5); strengthens tool steels."),
        el(24, "Cr", "Chromium", "51.996", ElementCategory.TRANSITION_METAL, 6, 4, "d", "[Ar] 3d⁵ 4s¹", "Solid", "1.66", 4, 6, "Lustrous hard metal with half-filled 3d⁵ stability; key component in stainless steel."),
        el(25, "Mn", "Manganese", "54.938", ElementCategory.TRANSITION_METAL, 7, 4, "d", "[Ar] 3d⁵ 4s²", "Solid", "1.55", 4, 7, "Essential in steelmaking and batteries; forms strong oxidizing permanganate (MnO₄⁻)."),
        el(26, "Fe", "Iron", "55.845", ElementCategory.TRANSITION_METAL, 8, 4, "d", "[Ar] 3d⁶ 4s²", "Solid", "1.83", 4, 8, "Core structural metal of industry (steel) and oxygen-carrying center of hemoglobin."),
        el(27, "Co", "Cobalt", "58.933", ElementCategory.TRANSITION_METAL, 9, 4, "d", "[Ar] 3d⁷ 4s²", "Solid", "1.88", 4, 9, "Ferromagnetic metal used in Li-ion cathodes, superalloys, vitamin B₁₂, and deep blue pigments."),
        el(28, "Ni", "Nickel", "58.693", ElementCategory.TRANSITION_METAL, 10, 4, "d", "[Ar] 3d⁸ 4s²", "Solid", "1.91", 4, 10, "Corrosion-resistant metal used in coins, stainless steel, and hydrogenation catalysts."),
        el(29, "Cu", "Copper", "63.546", ElementCategory.TRANSITION_METAL, 11, 4, "d", "[Ar] 3d¹⁰ 4s¹", "Solid", "1.90", 4, 11, "Reddish metal with exceptional electrical and thermal conductivity; forms bronze and brass."),
        el(30, "Zn", "Zinc", "65.38", ElementCategory.TRANSITION_METAL, 12, 4, "d", "[Ar] 3d¹⁰ 4s²", "Solid", "1.65", 4, 12, "Used to galvanize steel against rust, in dry-cell batteries, and as an enzyme cofactor."),
        el(31, "Ga", "Gallium", "69.723", ElementCategory.POST_TRANSITION, 13, 4, "p", "[Ar] 3d¹⁰ 4s² 4p¹", "Solid", "1.81", 4, 13, "Melts just above room temperature (29.8 °C); used in GaAs semiconductors and blue LEDs."),
        el(32, "Ge", "Germanium", "72.630", ElementCategory.METALLOID, 14, 4, "p", "[Ar] 3d¹⁰ 4s² 4p²", "Solid", "2.01", 4, 14, "Grayish metalloid used in fiber-optic systems, infrared lenses, and early transistors."),
        el(33, "As", "Arsenic", "74.922", ElementCategory.METALLOID, 15, 4, "p", "[Ar] 3d¹⁰ 4s² 4p³", "Solid", "2.18", 4, 15, "Toxic metalloid used as an n-type dopant in semiconductors and wood preservatives."),
        el(34, "Se", "Selenium", "78.971", ElementCategory.REACTIVE_NONMETAL, 16, 4, "p", "[Ar] 3d¹⁰ 4s² 4p⁴", "Solid", "2.55", 4, 16, "Photoconductive nonmetal whose electrical resistance drops in light; trace antioxidant nutrient."),
        el(35, "Br", "Bromine", "79.904", ElementCategory.HALOGEN, 17, 4, "p", "[Ar] 3d¹⁰ 4s² 4p⁵", "Liquid", "2.96", 4, 17, "Only nonmetallic element that is liquid at room temperature; reddish-brown fuming halogen."),
        el(36, "Kr", "Krypton", "83.798", ElementCategory.NOBLE_GAS, 18, 4, "p", "[Ar] 3d¹⁰ 4s² 4p⁶", "Gas", "3.00", 4, 18, "Heavy noble gas used in high-intensity photography flashes and energy-efficient windows."),

        // Period 5
        el(37, "Rb", "Rubidium", "85.468", ElementCategory.ALKALI_METAL, 1, 5, "s", "[Kr] 5s¹", "Solid", "0.82", 5, 1, "Very soft, highly reactive alkali metal used in atomic clocks and specialty glass."),
        el(38, "Sr", "Strontium", "87.62", ElementCategory.ALKALINE_EARTH, 2, 5, "s", "[Kr] 5s²", "Solid", "0.95", 5, 2, "Alkaline earth metal producing brilliant crimson-red flames in fireworks and flares."),
        el(39, "Y", "Yttrium", "88.906", ElementCategory.TRANSITION_METAL, 3, 5, "d", "[Kr] 4d¹ 5s²", "Solid", "1.22", 5, 3, "Transition metal used in YAG lasers, LED phosphors, and high-temperature superconductors."),
        el(40, "Zr", "Zirconium", "91.224", ElementCategory.TRANSITION_METAL, 4, 5, "d", "[Kr] 4d² 5s²", "Solid", "1.33", 5, 4, "Highly corrosion-resistant metal with low neutron absorption; used in nuclear cladding and ceramics."),
        el(41, "Nb", "Niobium", "92.906", ElementCategory.TRANSITION_METAL, 5, 5, "d", "[Kr] 4d⁴ 5s¹", "Solid", "1.6", 5, 5, "Ductile refractory metal used in superconducting MRI magnets and high-strength steel alloys."),
        el(42, "Mo", "Molybdenum", "95.95", ElementCategory.TRANSITION_METAL, 6, 5, "d", "[Kr] 4d⁵ 5s¹", "Solid", "2.16", 5, 6, "High-melting transition metal strengthening structural steel and catalyzing nitrogenase enzymes."),
        el(43, "Tc", "Technetium", "(98)", ElementCategory.TRANSITION_METAL, 7, 5, "d", "[Kr] 4d⁵ 5s²", "Solid", "1.9", 5, 7, "Lightest element with no stable isotopes; Tc-99m is widely used in nuclear medical imaging."),
        el(44, "Ru", "Ruthenium", "101.07", ElementCategory.TRANSITION_METAL, 8, 5, "d", "[Kr] 4d⁷ 5s¹", "Solid", "2.2", 5, 8, "Rare platinum-group metal used in wear-resistant electrical contacts and olefin catalysts."),
        el(45, "Rh", "Rhodium", "102.91", ElementCategory.TRANSITION_METAL, 9, 5, "d", "[Kr] 4d⁸ 5s¹", "Solid", "2.28", 5, 9, "Reflective, corrosion-proof noble metal essential in automotive catalytic converters."),
        el(46, "Pd", "Palladium", "106.42", ElementCategory.TRANSITION_METAL, 10, 5, "d", "[Kr] 4d¹⁰", "Solid", "2.20", 5, 10, "Absorbs up to 900x its own volume of hydrogen; key catalyst in organic cross-coupling reactions."),
        el(47, "Ag", "Silver", "107.87", ElementCategory.TRANSITION_METAL, 11, 5, "d", "[Kr] 4d¹⁰ 5s¹", "Solid", "1.93", 5, 11, "Highest electrical and thermal conductivity of any element; prized for electronics and optics."),
        el(48, "Cd", "Cadmium", "112.41", ElementCategory.TRANSITION_METAL, 12, 5, "d", "[Kr] 4d¹⁰ 5s²", "Solid", "1.69", 5, 12, "Soft bluish-white toxic metal historically used in NiCd batteries and quantum dots."),
        el(49, "In", "Indium", "114.82", ElementCategory.POST_TRANSITION, 13, 5, "p", "[Kr] 4d¹⁰ 5s² 5p¹", "Solid", "1.78", 5, 13, "Very soft metal used in indium tin oxide (ITO) transparent touchscreens and LCD displays."),
        el(50, "Sn", "Tin", "118.71", ElementCategory.POST_TRANSITION, 14, 5, "p", "[Kr] 4d¹⁰ 5s² 5p²", "Solid", "1.96", 5, 14, "Malleable metal used in lead-free electronic solder, tin plating, and bronze alloys."),
        el(51, "Sb", "Antimony", "121.76", ElementCategory.METALLOID, 15, 5, "p", "[Kr] 4d¹⁰ 5s² 5p³", "Solid", "2.05", 5, 15, "Brittle metalloid used in flame retardants, lead-acid battery grids, and alloys."),
        el(52, "Te", "Tellurium", "127.60", ElementCategory.METALLOID, 16, 5, "p", "[Kr] 4d¹⁰ 5s² 5p⁴", "Solid", "2.1", 5, 16, "Rare metalloid used in CdTe thin-film solar panels and thermoelectric coolers."),
        el(53, "I", "Iodine", "126.90", ElementCategory.HALOGEN, 17, 5, "p", "[Kr] 4d¹⁰ 5s² 5p⁵", "Solid", "2.66", 5, 17, "Dark violet solid that sublimes into purple vapor; vital for thyroid hormone synthesis."),
        el(54, "Xe", "Xenon", "131.29", ElementCategory.NOBLE_GAS, 18, 5, "p", "[Kr] 4d¹⁰ 5s² 5p⁶", "Gas", "2.60", 5, 18, "Dense noble gas used in spacecraft ion thrusters, HID headlights, and general anesthesia."),

        // Period 6
        el(55, "Cs", "Cesium", "132.91", ElementCategory.ALKALI_METAL, 1, 6, "s", "[Xe] 6s¹", "Solid", "0.79", 6, 1, "Golden, ultra-reactive alkali metal melting at 28.5 °C; defines the SI second via atomic clocks."),
        el(56, "Ba", "Barium", "137.33", ElementCategory.ALKALINE_EARTH, 2, 6, "s", "[Xe] 6s²", "Solid", "0.89", 6, 2, "Heavy alkaline earth metal; BaSO₄ is an X-ray radiocontrast agent, and salts burn green."),
        // Lanthanides (57..71) placed on row 9, cols 4..18
        el(57, "La", "Lanthanum", "138.91", ElementCategory.LANTHANIDE, null, 6, "f", "[Xe] 5d¹ 6s²", "Solid", "1.10", 9, 4, "Prototype lanthanide used in high-refractive camera lenses and NiMH hybrid car batteries."),
        el(58, "Ce", "Cerium", "140.12", ElementCategory.LANTHANIDE, null, 6, "f", "[Xe] 4f¹ 5d¹ 6s²", "Solid", "1.12", 9, 5, "Most abundant rare-earth metal; used in catalytic converters, glass polishing, and lighter flints."),
        el(59, "Pr", "Praseodymium", "140.91", ElementCategory.LANTHANIDE, null, 6, "f", "[Xe] 4f³ 6s²", "Solid", "1.13", 9, 6, "Rare-earth metal used to make high-strength magnets and yellow-green welder's goggles."),
        el(60, "Nd", "Neodymium", "144.24", ElementCategory.LANTHANIDE, null, 6, "f", "[Xe] 4f⁴ 6s²", "Solid", "1.14", 9, 7, "Forms Nd₂Fe₁₄B, the strongest permanent magnets known, used in headphones and EV motors."),
        el(61, "Pm", "Promethium", "(145)", ElementCategory.LANTHANIDE, null, 6, "f", "[Xe] 4f⁵ 6s²", "Solid", "1.13", 9, 8, "Only radioactive lanthanide with no stable isotopes; used in miniature nuclear batteries."),
        el(62, "Sm", "Samarium", "150.36", ElementCategory.LANTHANIDE, null, 6, "f", "[Xe] 4f⁶ 6s²", "Solid", "1.17", 9, 9, "Used in high-temperature SmCo permanent magnets and neutron-absorbing control rods."),
        el(63, "Eu", "Europium", "151.96", ElementCategory.LANTHANIDE, null, 6, "f", "[Xe] 4f⁷ 6s²", "Solid", "1.2", 9, 10, "Most reactive lanthanide; provides red and blue phosphors in LEDs and anti-counterfeit banknotes."),
        el(64, "Gd", "Gadolinium", "157.25", ElementCategory.LANTHANIDE, null, 6, "f", "[Xe] 4f⁷ 5d¹ 6s²", "Solid", "1.20", 9, 11, "Strongly paramagnetic lanthanide with 7 unpaired electrons; key MRI contrast agent."),
        el(65, "Tb", "Terbium", "158.93", ElementCategory.LANTHANIDE, null, 6, "f", "[Xe] 4f⁹ 6s²", "Solid", "1.2", 9, 12, "Silvery rare-earth metal emitting bright green fluorescence in screens and solid-state devices."),
        el(66, "Dy", "Dysprosium", "162.50", ElementCategory.LANTHANIDE, null, 6, "f", "[Xe] 4f¹⁰ 6s²", "Solid", "1.22", 9, 13, "Added to neodymium magnets to retain magnetization at high operating temperatures."),
        el(67, "Ho", "Holmium", "164.93", ElementCategory.LANTHANIDE, null, 6, "f", "[Xe] 4f¹¹ 6s²", "Solid", "1.23", 9, 14, "Possesses the highest magnetic moment of any naturally occurring element; used in medical lasers."),
        el(68, "Er", "Erbium", "167.26", ElementCategory.LANTHANIDE, null, 6, "f", "[Xe] 4f¹² 6s²", "Solid", "1.24", 9, 15, "Pink-ion lanthanide critical for amplifying light signals in undersea fiber-optic cables."),
        el(69, "Tm", "Thulium", "168.93", ElementCategory.LANTHANIDE, null, 6, "f", "[Xe] 4f¹³ 6s²", "Solid", "1.25", 9, 16, "Rarest non-radioactive lanthanide; used in portable X-ray sources and surgical lasers."),
        el(70, "Yb", "Ytterbium", "173.05", ElementCategory.LANTHANIDE, null, 6, "f", "[Xe] 4f¹⁴ 6s²", "Solid", "1.1", 9, 17, "Closed 4f¹⁴ shell lanthanide used in optical lattice atomic clocks and fiber lasers."),
        el(71, "Lu", "Lutetium", "174.97", ElementCategory.LANTHANIDE, null, 6, "d", "[Xe] 4f¹⁴ 5d¹ 6s²", "Solid", "1.27", 9, 18, "Densest and hardest lanthanide; used in PET scan detectors and petroleum cracking catalysts."),

        el(72, "Hf", "Hafnium", "178.49", ElementCategory.TRANSITION_METAL, 4, 6, "d", "[Xe] 4f¹⁴ 5d² 6s²", "Solid", "1.3", 6, 4, "High-k gate dielectric in modern microprocessors and strong neutron absorber in reactors."),
        el(73, "Ta", "Tantalum", "180.95", ElementCategory.TRANSITION_METAL, 5, 6, "d", "[Xe] 4f¹⁴ 5d³ 6s²", "Solid", "1.5", 6, 5, "Ultra-corrosion-resistant refractory metal used in surgical implants and electronics capacitors."),
        el(74, "W", "Tungsten", "183.84", ElementCategory.TRANSITION_METAL, 6, 6, "d", "[Xe] 4f¹⁴ 5d⁴ 6s²", "Solid", "2.36", 6, 6, "Highest melting point of all metals (3422 °C); used in filaments, TIG electrodes, and carbide tools."),
        el(75, "Re", "Rhenium", "186.21", ElementCategory.TRANSITION_METAL, 7, 6, "d", "[Xe] 4f¹⁴ 5d⁵ 6s²", "Solid", "1.9", 6, 7, "Ultra-rare, ultra-high-melting metal used in jet engine turbine superalloys."),
        el(76, "Os", "Osmium", "190.23", ElementCategory.TRANSITION_METAL, 8, 6, "d", "[Xe] 4f¹⁴ 5d⁶ 6s²", "Solid", "2.2", 6, 8, "Densest naturally occurring element (22.59 g/cm³); hard bluish-white platinum-group metal."),
        el(77, "Ir", "Iridium", "192.22", ElementCategory.TRANSITION_METAL, 9, 6, "d", "[Xe] 4f¹⁴ 5d⁷ 6s²", "Solid", "2.20", 6, 9, "Most corrosion-resistant metal known; abundant in the K-Pg asteroid impact clay boundary."),
        el(78, "Pt", "Platinum", "195.08", ElementCategory.TRANSITION_METAL, 10, 6, "d", "[Xe] 4f¹⁴ 5d⁹ 6s¹", "Solid", "2.28", 6, 10, "Precious catalytic metal used in fuel cells, catalytic converters, and cisplatin chemotherapy."),
        el(79, "Au", "Gold", "196.97", ElementCategory.TRANSITION_METAL, 11, 6, "d", "[Xe] 4f¹⁴ 5d¹⁰ 6s¹", "Solid", "2.54", 6, 11, "Malleable, non-tarnishing noble metal prized for reliable microelectronics contacts and bullion."),
        el(80, "Hg", "Mercury", "200.59", ElementCategory.TRANSITION_METAL, 12, 6, "d", "[Xe] 4f¹⁴ 5d¹⁰ 6s²", "Liquid", "2.00", 6, 12, "Only metal that is liquid at standard room temperature; forms amalgams with other metals."),
        el(81, "Tl", "Thallium", "204.38", ElementCategory.POST_TRANSITION, 13, 6, "p", "[Xe] 4f¹⁴ 5d¹⁰ 6s² 6p¹", "Solid", "1.62", 6, 13, "Soft toxic post-transition metal used in specialized infrared optics and superconductors."),
        el(82, "Pb", "Lead", "207.2", ElementCategory.POST_TRANSITION, 14, 6, "p", "[Xe] 4f¹⁴ 5d¹⁰ 6s² 6p²", "Solid", "2.33", 6, 14, "Dense, malleable metal used in radiation shielding and lead-acid storage batteries."),
        el(83, "Bi", "Bismuth", "208.98", ElementCategory.POST_TRANSITION, 15, 6, "p", "[Xe] 4f¹⁴ 5d¹⁰ 6s² 6p³", "Solid", "2.02", 6, 15, "Forms iridescent hopper crystals and is the heaviest element with negligible radioactivity."),
        el(84, "Po", "Polonium", "(209)", ElementCategory.POST_TRANSITION, 16, 6, "p", "[Xe] 4f¹⁴ 5d¹⁰ 6s² 6p⁴", "Solid", "2.0", 6, 16, "Intensely radioactive alpha-emitter discovered by Marie and Pierre Curie in 1898."),
        el(85, "At", "Astatine", "(210)", ElementCategory.HALOGEN, 17, 6, "p", "[Xe] 4f¹⁴ 5d¹⁰ 6s² 6p⁵", "Solid", "2.2", 6, 17, "Rarest naturally occurring element in Earth's crust; studied for targeted alpha radiotherapy."),
        el(86, "Rn", "Radon", "(222)", ElementCategory.NOBLE_GAS, 18, 6, "p", "[Xe] 4f¹⁴ 5d¹⁰ 6s² 6p⁶", "Gas", "2.2", 6, 18, "Dense radioactive noble gas formed from underground radium decay."),

        // Period 7
        el(87, "Fr", "Francium", "(223)", ElementCategory.ALKALI_METAL, 1, 7, "s", "[Rn] 7s¹", "Solid", "0.7", 7, 1, "Extremely radioactive alkali metal with a 22-minute longest half-life; second rarest natural element."),
        el(88, "Ra", "Radium", "(226)", ElementCategory.ALKALINE_EARTH, 2, 7, "s", "[Rn] 7s²", "Solid", "0.9", 7, 2, "Luminescent radioactive alkaline earth metal isolated from pitchblende ore by the Curies."),
        // Actinides (89..103) placed on row 10, cols 4..18
        el(89, "Ac", "Actinium", "(227)", ElementCategory.ACTINIDE, null, 7, "f", "[Rn] 6d¹ 7s²", "Solid", "1.1", 10, 4, "Silvery radioactive metal that glows pale blue in the dark; gives the actinide series its name."),
        el(90, "Th", "Thorium", "232.04", ElementCategory.ACTINIDE, null, 7, "f", "[Rn] 6d² 7s²", "Solid", "1.3", 10, 5, "Weakly radioactive actinide more abundant than uranium; researched for next-gen nuclear fuel."),
        el(91, "Pa", "Protactinium", "231.04", ElementCategory.ACTINIDE, null, 7, "f", "[Rn] 5f² 6d¹ 7s²", "Solid", "1.5", 10, 6, "Scarce, dense, radioactive actinide intermediate between thorium and uranium."),
        el(92, "U", "Uranium", "238.03", ElementCategory.ACTINIDE, null, 7, "f", "[Rn] 5f³ 6d¹ 7s²", "Solid", "1.38", 10, 7, "Heavy fissile actinide (U-235) powering nuclear reactors and dating ancient geological rocks."),
        el(93, "Np", "Neptunium", "(237)", ElementCategory.ACTINIDE, null, 7, "f", "[Rn] 5f⁴ 6d¹ 7s²", "Solid", "1.36", 10, 8, "First synthetic transuranium actinide, produced in nuclear reactors from uranium."),
        el(94, "Pu", "Plutonium", "(244)", ElementCategory.ACTINIDE, null, 7, "f", "[Rn] 5f⁶ 7s²", "Solid", "1.28", 10, 9, "Fissile actinide; Pu-238 powers deep-space RTG probes like Voyager and Perseverance."),
        el(95, "Am", "Americium", "(243)", ElementCategory.ACTINIDE, null, 7, "f", "[Rn] 5f⁷ 7s²", "Solid", "1.3", 10, 10, "Synthetic alpha-emitter used in minuscule amounts inside household ionization smoke detectors."),
        el(96, "Cm", "Curium", "(247)", ElementCategory.ACTINIDE, null, 7, "f", "[Rn] 5f⁷ 6d¹ 7s²", "Solid", "1.3", 10, 11, "Radioactive actinide used in alpha-particle X-ray spectrometers on Mars rovers."),
        el(97, "Bk", "Berkelium", "(247)", ElementCategory.ACTINIDE, null, 7, "f", "[Rn] 5f⁹ 7s²", "Solid", "1.3", 10, 12, "Transuranic element synthesized at Berkeley; primarily used to synthesize heavier elements."),
        el(98, "Cf", "Californium", "(251)", ElementCategory.ACTINIDE, null, 7, "f", "[Rn] 5f¹⁰ 7s²", "Solid", "1.3", 10, 13, "Strong neutron emitter (Cf-252) used to start up nuclear reactors and detect minerals."),
        el(99, "Es", "Einsteinium", "(252)", ElementCategory.ACTINIDE, null, 7, "f", "[Rn] 5f¹¹ 7s²", "Solid", "1.3", 10, 14, "Synthetic actinide named after Albert Einstein; glows blue from intense self-radiation."),
        el(100, "Fm", "Fermium", "(257)", ElementCategory.ACTINIDE, null, 7, "f", "[Rn] 5f¹² 7s²", "Solid", "1.3", 10, 15, "Heaviest element formable via neutron bombardment of lighter elements."),
        el(101, "Md", "Mendelevium", "(258)", ElementCategory.ACTINIDE, null, 7, "f", "[Rn] 5f¹³ 7s²", "Solid", "1.3", 10, 16, "Synthetic actinide named in honor of Periodic Table creator Dmitri Mendeleev."),
        el(102, "No", "Nobelium", "(259)", ElementCategory.ACTINIDE, null, 7, "f", "[Rn] 5f¹⁴ 7s²", "Solid", "1.3", 10, 17, "Radioactive actinide with a filled 5f¹⁴ shell, showing an unusually stable +2 oxidation state."),
        el(103, "Lr", "Lawrencium", "(266)", ElementCategory.ACTINIDE, null, 7, "d", "[Rn] 5f¹⁴ 7s² 7p¹", "Solid", "1.3", 10, 18, "Final member of the actinide series, named after cyclotron inventor Ernest Lawrence."),

        el(104, "Rf", "Rutherfordium", "(267)", ElementCategory.TRANSITION_METAL, 4, 7, "d", "[Rn] 5f¹⁴ 6d² 7s²", "Solid", "—", 7, 4, "First transactinide superheavy element; short-lived synthetic Group 4 metal."),
        el(105, "Db", "Dubnium", "(268)", ElementCategory.TRANSITION_METAL, 5, 7, "d", "[Rn] 5f¹⁴ 6d³ 7s²", "Solid", "—", 7, 5, "Synthetic Group 5 superheavy element named after the Joint Institute for Nuclear Research in Dubna."),
        el(106, "Sg", "Seaborgium", "(269)", ElementCategory.TRANSITION_METAL, 6, 7, "d", "[Rn] 5f¹⁴ 6d⁴ 7s²", "Solid", "—", 7, 6, "Synthetic Group 6 element named after Glenn T. Seaborg; behaves similarly to tungsten."),
        el(107, "Bh", "Bohrium", "(270)", ElementCategory.TRANSITION_METAL, 7, 7, "d", "[Rn] 5f¹⁴ 6d⁵ 7s²", "Solid", "—", 7, 7, "Synthetic Group 7 element named after atomic theorist Niels Bohr."),
        el(108, "Hs", "Hassium", "(277)", ElementCategory.TRANSITION_METAL, 8, 7, "d", "[Rn] 5f¹⁴ 6d⁶ 7s²", "Solid", "—", 7, 8, "Synthetic Group 8 element forming volatile tetroxides similar to osmium."),
        el(109, "Mt", "Meitnerium", "(278)", ElementCategory.TRANSITION_METAL, 9, 7, "d", "[Rn] 5f¹⁴ 6d⁷ 7s²", "Solid", "—", 7, 9, "Synthetic Group 9 superheavy element honoring nuclear fission pioneer Lise Meitner."),
        el(110, "Ds", "Darmstadtium", "(281)", ElementCategory.TRANSITION_METAL, 10, 7, "d", "[Rn] 5f¹⁴ 6d⁸ 7s²", "Solid", "—", 7, 10, "Synthetic Group 10 element discovered at GSI Helmholtz Centre in Darmstadt, Germany."),
        el(111, "Rg", "Roentgenium", "(282)", ElementCategory.TRANSITION_METAL, 11, 7, "d", "[Rn] 5f¹⁴ 6d⁹ 7s²", "Solid", "—", 7, 11, "Synthetic Group 11 coinage-group superheavy element honoring X-ray discoverer Wilhelm Röntgen."),
        el(112, "Cn", "Copernicium", "(285)", ElementCategory.TRANSITION_METAL, 12, 7, "d", "[Rn] 5f¹⁴ 6d¹⁰ 7s²", "Liquid", "—", 7, 12, "Relativistic effects give this Group 12 superheavy element extreme volatility near room temperature."),
        el(113, "Nh", "Nihonium", "(286)", ElementCategory.POST_TRANSITION, 13, 7, "p", "[Rn] 5f¹⁴ 6d¹⁰ 7s² 7p¹", "Solid", "—", 7, 13, "First element discovered in Asia (RIKEN, Japan); named after Nihon (Japan)."),
        el(114, "Fl", "Flerovium", "(289)", ElementCategory.POST_TRANSITION, 14, 7, "p", "[Rn] 5f¹⁴ 6d¹⁰ 7s² 7p²", "Solid", "—", 7, 14, "Superheavy Group 14 element exhibiting quasi-noble-gas behavior due to relativistic shell effects."),
        el(115, "Mc", "Moscovium", "(290)", ElementCategory.POST_TRANSITION, 15, 7, "p", "[Rn] 5f¹⁴ 6d¹⁰ 7s² 7p³", "Solid", "—", 7, 15, "Synthetic Group 15 element decaying rapidly into nihonium via alpha emission."),
        el(116, "Lv", "Livermorium", "(293)", ElementCategory.POST_TRANSITION, 16, 7, "p", "[Rn] 5f¹⁴ 6d¹⁰ 7s² 7p⁴", "Solid", "—", 7, 16, "Synthetic Group 16 superheavy element honoring Lawrence Livermore National Laboratory."),
        el(117, "Ts", "Tennessine", "(294)", ElementCategory.HALOGEN, 17, 7, "p", "[Rn] 5f¹⁴ 6d¹⁰ 7s² 7p⁵", "Solid", "—", 7, 17, "Second-heaviest known element; sits at the bottom of Group 17 with metalloid-like traits."),
        el(118, "Og", "Oganesson", "(294)", ElementCategory.NOBLE_GAS, 18, 7, "p", "[Rn] 5f¹⁴ 6d¹⁰ 7s² 7p⁶", "Solid", "—", 7, 18, "Heaviest element on the Periodic Table; predicted to be solid and reactive despite Group 18 placement.")
    )

    val byAtomicNumber: Map<Int, PeriodicElement> = elements.associateBy { it.atomicNumber }

    fun search(query: String): List<PeriodicElement> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return elements
        return elements.filter { el ->
            el.atomicNumber.toString() == q ||
                el.symbol.lowercase().contains(q) ||
                el.name.lowercase().contains(q) ||
                el.category.label.lowercase().contains(q)
        }
    }
}
