package com.lernspace.app.core.handbook

/**
 * Curated academic reference repository powering the Learnspace Handbook.
 * Covers Chemistry, Mathematics, Physics, Biology, Social Studies, and Symbols.
 */
object HandbookRepository {

    val sections: List<HandbookSection> = listOf(
        // ─────────────────────────────────────────────────────────────────────
        // 1. CHEMISTRY (Periodic Table is rendered interactively above these)
        // ─────────────────────────────────────────────────────────────────────
        HandbookSection(
            id = "chem_polyatomic_ions",
            category = HandbookCategory.CHEMISTRY,
            title = "Common Polyatomic Ions",
            subtitle = "Essential cations & anions for formula writing and stoichiometry",
            tags = listOf("ions", "polyatomic", "charge", "nitrate", "sulfate", "phosphate", "ammonium"),
            blocks = listOf(
                HandbookBlock.DataTable(
                    headers = listOf("Name", "Formula", "Charge"),
                    rows = listOf(
                        listOf("Ammonium", "NH₄⁺", "+1"),
                        listOf("Hydronium", "H₃O⁺", "+1"),
                        listOf("Hydroxide", "OH⁻", "-1"),
                        listOf("Nitrate", "NO₃⁻", "-1"),
                        listOf("Nitrite", "NO₂⁻", "-1"),
                        listOf("Acetate", "CH₃COO⁻", "-1"),
                        listOf("Bicarbonate", "HCO₃⁻", "-1"),
                        listOf("Permanganate", "MnO₄⁻", "-1"),
                        listOf("Cyanide", "CN⁻", "-1"),
                        listOf("Carbonate", "CO₃²⁻", "-2"),
                        listOf("Sulfate", "SO₄²⁻", "-2"),
                        listOf("Sulfite", "SO₃²⁻", "-2"),
                        listOf("Chromate", "CrO₄²⁻", "-2"),
                        listOf("Dichromate", "Cr₂O₇²⁻", "-2"),
                        listOf("Phosphate", "PO₄³⁻", "-3")
                    ),
                    columnWeights = listOf(1.3f, 1.1f, 0.7f)
                )
            )
        ),
        HandbookSection(
            id = "chem_acids_bases",
            category = HandbookCategory.CHEMISTRY,
            title = "Strong Acids & Strong Bases",
            subtitle = "Complete dissociation electrolytes in aqueous solution",
            tags = listOf("acid", "base", "pH", "HCl", "H2SO4", "NaOH", "KOH"),
            blocks = listOf(
                HandbookBlock.KeyValueList(
                    items = listOf(
                        "Strong Acids (7)" to "HCl, HBr, HI, HNO₃, H₂SO₄ (1st H⁺), HClO₃, HClO₄",
                        "Strong Bases (Group 1)" to "LiOH, NaOH, KOH, RbOH, CsOH",
                        "Strong Bases (Group 2)" to "Ca(OH)₂, Sr(OH)₂, Ba(OH)₂",
                        "Weak Acid Examples" to "CH₃COOH (acetic), HF, H₂CO₃, H₃PO₄, HCN",
                        "Weak Base Examples" to "NH₃ (ammonia), C₅H₅N (pyridine), Fe(OH)₃"
                    )
                )
            )
        ),
        HandbookSection(
            id = "chem_formulas",
            category = HandbookCategory.CHEMISTRY,
            title = "Stoichiometry, Solutions, pH & Gas Laws",
            subtitle = "Core quantitative chemistry equations",
            tags = listOf("moles", "molarity", "pH", "ideal gas", "PV=nRT", "thermochemistry", "q=mcΔT"),
            blocks = listOf(
                HandbookBlock.FormulaList(
                    items = listOf(
                        FormulaEntry("Moles from Mass", "n = m / M", "m in g, M = molar mass (g/mol)"),
                        FormulaEntry("Moles from Particles", "n = N / Nₐ", "Nₐ = 6.022 × 10²³ mol⁻¹"),
                        FormulaEntry("Molarity", "M = n / V", "n in mol, V in liters (L)"),
                        FormulaEntry("Dilution Law", "M₁V₁ = M₂V₂", "Conserves solute moles"),
                        FormulaEntry("pH & pOH", "pH = -log[H⁺],  pH + pOH = 14", "At 25 °C (Kw = 1.0 × 10⁻¹⁴)"),
                        FormulaEntry("Henderson-Hasselbalch", "pH = pKa + log([A⁻] / [HA])", "Buffer solution pH"),
                        FormulaEntry("Ideal Gas Law", "PV = nRT", "R = 0.08206 L·atm/(mol·K) = 8.314 J/(mol·K)"),
                        FormulaEntry("Combined Gas Law", "P₁V₁ / T₁ = P₂V₂ / T₂", "Temperature T strictly in Kelvin"),
                        FormulaEntry("Calorimetry Heat", "q = m · c · ΔT", "c(H₂O) = 4.184 J/(g·°C)"),
                        FormulaEntry("Gibbs Free Energy", "ΔG = ΔH - TΔS", "ΔG < 0 indicates spontaneous process")
                    )
                )
            )
        ),
        HandbookSection(
            id = "chem_reactivity",
            category = HandbookCategory.CHEMISTRY,
            title = "Metal Reactivity (Volta) Series",
            subtitle = "Decreasing tendency to oxidize (lose electrons)",
            tags = listOf("volta", "reactivity", "redox", "electrochemistry", "oxidation"),
            blocks = listOf(
                HandbookBlock.KeyValueList(
                    items = listOf(
                        "Most Reactive (Anode)" to "K > Ba > Ca > Na > Mg > Al (React readily with water/acids)",
                        "Moderate Reactivity" to "Mn > Zn > Cr > Fe > Cd > Co > Ni > Sn > Pb (Displace H⁺ from acids)",
                        "Reference Point" to "H₂ (Standard Hydrogen Electrode, E° = 0.00 V)",
                        "Least Reactive (Noble)" to "Cu < Hg < Ag < Pt < Au (Resist oxidation; positive E°)"
                    )
                )
            )
        ),

        // ─────────────────────────────────────────────────────────────────────
        // 2. MATHEMATICS
        // ─────────────────────────────────────────────────────────────────────
        HandbookSection(
            id = "math_trig_angles",
            category = HandbookCategory.MATHEMATICS,
            title = "Trigonometry Special Angles (0°–360°)",
            subtitle = "Exact values in degrees and radians",
            tags = listOf("trig", "trigonometry", "sin", "cos", "tan", "angles", "radian"),
            blocks = listOf(
                HandbookBlock.DataTable(
                    headers = listOf("Deg", "Rad", "sin θ", "cos θ", "tan θ"),
                    rows = listOf(
                        listOf("0°", "0", "0", "1", "0"),
                        listOf("30°", "π/6", "1/2", "√3/2", "√3/3"),
                        listOf("45°", "π/4", "√2/2", "√2/2", "1"),
                        listOf("60°", "π/3", "√3/2", "1/2", "√3"),
                        listOf("90°", "π/2", "1", "0", "undef."),
                        listOf("120°", "2π/3", "√3/2", "-1/2", "-√3"),
                        listOf("135°", "3π/4", "√2/2", "-√2/2", "-1"),
                        listOf("150°", "5π/6", "1/2", "-√3/2", "-√3/3"),
                        listOf("180°", "π", "0", "-1", "0"),
                        listOf("210°", "7π/6", "-1/2", "-√3/2", "√3/3"),
                        listOf("225°", "5π/4", "-√2/2", "-√2/2", "1"),
                        listOf("240°", "4π/3", "-√3/2", "-1/2", "√3"),
                        listOf("270°", "3π/2", "-1", "0", "undef."),
                        listOf("300°", "5π/3", "-√3/2", "1/2", "-√3"),
                        listOf("315°", "7π/4", "-√2/2", "√2/2", "-1"),
                        listOf("330°", "11π/6", "-1/2", "√3/2", "-√3/3"),
                        listOf("360°", "2π", "0", "1", "0")
                    ),
                    columnWeights = listOf(0.8f, 0.9f, 0.9f, 0.9f, 0.9f)
                )
            )
        ),
        HandbookSection(
            id = "math_trig_identities",
            category = HandbookCategory.MATHEMATICS,
            title = "Quadrant Signs (ASTC) & Trig Identities",
            subtitle = "Pythagorean, double-angle, and sum/difference rules",
            tags = listOf("ASTC", "quadrant", "pythagorean", "double angle", "law of sines", "cosines"),
            blocks = listOf(
                HandbookBlock.KeyValueList(
                    items = listOf(
                        "Quadrant I (0°–90°)" to "All positive (sin +, cos +, tan +)",
                        "Quadrant II (90°–180°)" to "Sine positive (sin +, cos -, tan -)",
                        "Quadrant III (180°–270°)" to "Tangent positive (sin -, cos -, tan +)",
                        "Quadrant IV (270°–360°)" to "Cosine positive (sin -, cos +, tan -)"
                    )
                ),
                HandbookBlock.FormulaList(
                    items = listOf(
                        FormulaEntry("Pythagorean", "sin²θ + cos²θ = 1", "Also 1 + tan²θ = sec²θ"),
                        FormulaEntry("Sum/Diff Sine", "sin(α ± β) = sinα cosβ ± cosα sinβ"),
                        FormulaEntry("Sum/Diff Cosine", "cos(α ± β) = cosα cosβ ∓ sinα sinβ"),
                        FormulaEntry("Double-Angle Sin", "sin(2θ) = 2 sinθ cosθ"),
                        FormulaEntry("Double-Angle Cos", "cos(2θ) = cos²θ - sin²θ = 2cos²θ - 1"),
                        FormulaEntry("Law of Sines", "a / sinA = b / sinB = c / sinC = 2R"),
                        FormulaEntry("Law of Cosines", "c² = a² + b² - 2ab cosC")
                    )
                )
            )
        ),
        HandbookSection(
            id = "math_calculus",
            category = HandbookCategory.MATHEMATICS,
            title = "Calculus: Derivatives & Integrals",
            subtitle = "Essential differentiation rules and antiderivatives",
            tags = listOf("calculus", "derivative", "integral", "chain rule", "product rule"),
            blocks = listOf(
                HandbookBlock.DataTable(
                    headers = listOf("Function f(x)", "Derivative f'(x)", "Integral ∫f(x)dx"),
                    rows = listOf(
                        listOf("xⁿ (n ≠ -1)", "n·xⁿ⁻¹", "xⁿ⁺¹ / (n + 1) + C"),
                        listOf("1 / x", "-1 / x²", "ln|x| + C"),
                        listOf("eˣ", "eˣ", "eˣ + C"),
                        listOf("aˣ", "aˣ · ln(a)", "aˣ / ln(a) + C"),
                        listOf("ln(x)", "1 / x", "x ln(x) - x + C"),
                        listOf("sin(x)", "cos(x)", "-cos(x) + C"),
                        listOf("cos(x)", "-sin(x)", "sin(x) + C"),
                        listOf("tan(x)", "sec²(x)", "-ln|cos(x)| + C")
                    ),
                    columnWeights = listOf(1.0f, 1.0f, 1.3f)
                ),
                HandbookBlock.FormulaList(
                    items = listOf(
                        FormulaEntry("Product Rule", "(uv)' = u'v + uv'"),
                        FormulaEntry("Quotient Rule", "(u/v)' = (u'v - uv') / v²"),
                        FormulaEntry("Chain Rule", "d/dx [f(g(x))] = f'(g(x)) · g'(x)"),
                        FormulaEntry("Integration by Parts", "∫u dv = uv - ∫v du")
                    )
                )
            )
        ),
        HandbookSection(
            id = "math_algebra_sequences",
            category = HandbookCategory.MATHEMATICS,
            title = "Algebra, Exponents, Logs & Sequences",
            subtitle = "Core algebraic identities and series formulas",
            tags = listOf("algebra", "quadratic", "logarithm", "exponent", "arithmetic", "geometric"),
            blocks = listOf(
                HandbookBlock.FormulaList(
                    items = listOf(
                        FormulaEntry("Quadratic Formula", "x = (-b ± √(b² - 4ac)) / 2a", "Discriminant D = b² - 4ac"),
                        FormulaEntry("Exponent Laws", "aᵐ·aⁿ = aᵐ⁺ⁿ,  (aᵐ)ⁿ = aᵐⁿ,  a⁻ⁿ = 1/aⁿ"),
                        FormulaEntry("Logarithm Rules", "log(ab) = log a + log b,  log(aᵏ) = k log a"),
                        FormulaEntry("Change of Base", "log_b(x) = ln(x) / ln(b)"),
                        FormulaEntry("Arithmetic nth Term", "aₙ = a₁ + (n - 1)d", "Sum: Sₙ = (n/2)(a₁ + aₙ)"),
                        FormulaEntry("Geometric nth Term", "aₙ = a₁ · rⁿ⁻¹", "Sum: Sₙ = a₁(1 - rⁿ) / (1 - r)"),
                        FormulaEntry("Infinite Geometric", "S∞ = a₁ / (1 - r)", "Valid when |r| < 1")
                    )
                )
            )
        ),
        HandbookSection(
            id = "math_geometry",
            category = HandbookCategory.MATHEMATICS,
            title = "2D & 3D Geometry Formulas",
            subtitle = "Area, perimeter, surface area, and volume",
            tags = listOf("geometry", "area", "volume", "circle", "sphere", "cone", "cylinder"),
            blocks = listOf(
                HandbookBlock.DataTable(
                    headers = listOf("Shape", "Area / Surface Area", "Perimeter / Volume"),
                    rows = listOf(
                        listOf("Circle", "A = πr²", "C = 2πr"),
                        listOf("Triangle", "A = ½bh", "P = a + b + c"),
                        listOf("Trapezoid", "A = ½(a + b)h", "P = sum of 4 sides"),
                        listOf("Cylinder", "SA = 2πr(r + h)", "V = πr²h"),
                        listOf("Cone", "SA = πr(r + l)", "V = ⅓πr²h"),
                        listOf("Sphere", "SA = 4πr²", "V = (4/3)πr³"),
                        listOf("Pyramid", "SA = B + ½Pl", "V = ⅓Bh")
                    ),
                    columnWeights = listOf(0.9f, 1.2f, 1.1f)
                )
            )
        ),

        // ─────────────────────────────────────────────────────────────────────
        // 3. PHYSICS
        // ─────────────────────────────────────────────────────────────────────
        HandbookSection(
            id = "phys_constants",
            category = HandbookCategory.PHYSICS,
            title = "Fundamental Physical Constants",
            subtitle = "CODATA standard values for mechanics, E&M, and quantum",
            tags = listOf("constants", "gravity", "speed of light", "planck", "boltzmann", "coulomb"),
            blocks = listOf(
                HandbookBlock.DataTable(
                    headers = listOf("Constant", "Symbol", "Value"),
                    rows = listOf(
                        listOf("Standard Gravity", "g", "9.81 m/s²"),
                        listOf("Speed of Light", "c", "2.998 × 10⁸ m/s"),
                        listOf("Gravitational Constant", "G", "6.674 × 10⁻¹¹ N·m²/kg²"),
                        listOf("Elementary Charge", "e", "1.602 × 10⁻¹⁹ C"),
                        listOf("Electron Mass", "mₑ", "9.109 × 10⁻³¹ kg"),
                        listOf("Proton Mass", "mₚ", "1.673 × 10⁻²⁷ kg"),
                        listOf("Planck Constant", "h", "6.626 × 10⁻³⁴ J·s"),
                        listOf("Boltzmann Constant", "k_B", "1.381 × 10⁻²³ J/K"),
                        listOf("Coulomb Constant", "kₑ", "8.988 × 10⁹ N·m²/C²"),
                        listOf("Vacuum Permittivity", "ε₀", "8.854 × 10⁻¹² F/m"),
                        listOf("Vacuum Permeability", "μ₀", "4π × 10⁻⁷ T·m/A"),
                        listOf("Avogadro Constant", "Nₐ", "6.022 × 10²³ mol⁻¹")
                    ),
                    columnWeights = listOf(1.3f, 0.6f, 1.4f)
                )
            )
        ),
        HandbookSection(
            id = "phys_si_prefixes",
            category = HandbookCategory.PHYSICS,
            title = "SI Unit Prefixes",
            subtitle = "Quick metric conversion factors from femto to tera",
            tags = listOf("SI", "prefixes", "nano", "micro", "milli", "kilo", "mega", "giga"),
            blocks = listOf(
                HandbookBlock.DataTable(
                    headers = listOf("Prefix", "Symbol", "Factor"),
                    rows = listOf(
                        listOf("Tera", "T", "10¹²"),
                        listOf("Giga", "G", "10⁹"),
                        listOf("Mega", "M", "10⁶"),
                        listOf("Kilo", "k", "10³"),
                        listOf("Centi", "c", "10⁻²"),
                        listOf("Milli", "m", "10⁻³"),
                        listOf("Micro", "μ", "10⁻⁶"),
                        listOf("Nano", "n", "10⁻⁹"),
                        listOf("Pico", "p", "10⁻¹²"),
                        listOf("Femto", "f", "10⁻¹⁵")
                    ),
                    columnWeights = listOf(1.0f, 0.7f, 0.9f)
                )
            )
        ),
        HandbookSection(
            id = "phys_mechanics",
            category = HandbookCategory.PHYSICS,
            title = "Mechanics: Kinematics, Forces & Energy",
            subtitle = "Motion, Newton's laws, work, energy, and momentum",
            tags = listOf("kinematics", "newton", "energy", "momentum", "torque", "gravity"),
            blocks = listOf(
                HandbookBlock.FormulaList(
                    items = listOf(
                        FormulaEntry("Velocity (Constant a)", "v = v₀ + a·t"),
                        FormulaEntry("Displacement", "Δx = v₀t + ½at²"),
                        FormulaEntry("Velocity-Displacement", "v² = v₀² + 2aΔx"),
                        FormulaEntry("Newton's 2nd Law", "ΣF = m · a"),
                        FormulaEntry("Static / Kinetic Friction", "f ≤ μₛN,  fₖ = μₖN"),
                        FormulaEntry("Centripetal Acceleration", "a_c = v² / r = ω²r"),
                        FormulaEntry("Work & Kinetic Energy", "W = F·d cosθ = ΔKE,  KE = ½mv²"),
                        FormulaEntry("Gravitational PE", "PE_g = mgh"),
                        FormulaEntry("Linear Momentum & Impulse", "p = mv,  J = FΔt = Δp"),
                        FormulaEntry("Newton's Gravitation", "F = G m₁m₂ / r²")
                    )
                )
            )
        ),
        HandbookSection(
            id = "phys_em_waves",
            category = HandbookCategory.PHYSICS,
            title = "Electricity, Magnetism, Waves & Optics",
            subtitle = "Circuits, fields, wave speed, and lenses",
            tags = listOf("electricity", "ohm", "coulomb", "magnetism", "waves", "optics", "snell"),
            blocks = listOf(
                HandbookBlock.FormulaList(
                    items = listOf(
                        FormulaEntry("Coulomb's Law", "F = kₑ |q₁q₂| / r²"),
                        FormulaEntry("Ohm's Law & Power", "V = IR,  P = IV = I²R = V²/R"),
                        FormulaEntry("Resistors", "Series: R = ΣRᵢ,  Parallel: 1/R = Σ(1/Rᵢ)"),
                        FormulaEntry("Capacitance", "C = Q / V,  U = ½CV²"),
                        FormulaEntry("Lorentz Magnetic Force", "F = qvB sinθ = ILB sinθ"),
                        FormulaEntry("Faraday Induction", "ε = -N (ΔΦ_B / Δt)"),
                        FormulaEntry("Wave Equation", "v = f · λ,  f = 1 / T"),
                        FormulaEntry("Snell's Law", "n₁ sinθ₁ = n₂ sinθ₂"),
                        FormulaEntry("Thin Lens / Mirror", "1/f = 1/d_o + 1/d_i,  M = -d_i / d_o")
                    )
                )
            )
        ),

        // ─────────────────────────────────────────────────────────────────────
        // 4. BIOLOGY
        // ─────────────────────────────────────────────────────────────────────
        HandbookSection(
            id = "bio_organelles",
            category = HandbookCategory.BIOLOGY,
            title = "Cell Organelles (Plant vs. Animal)",
            subtitle = "Key eukaryotic cell structures and primary roles",
            tags = listOf("cell", "organelle", "mitochondria", "chloroplast", "ribosome", "golgi"),
            blocks = listOf(
                HandbookBlock.DataTable(
                    headers = listOf("Organelle", "Primary Function", "Plant / Animal"),
                    rows = listOf(
                        listOf("Nucleus", "Stores DNA; regulates gene expression", "Both"),
                        listOf("Mitochondrion", "ATP synthesis via aerobic respiration", "Both"),
                        listOf("Ribosome", "Protein synthesis (mRNA translation)", "Both"),
                        listOf("Rough ER", "Folds & modifies secreted/membrane proteins", "Both"),
                        listOf("Smooth ER", "Lipid synthesis & detoxification", "Both"),
                        listOf("Golgi Apparatus", "Sorts, packages, and ships proteins", "Both"),
                        listOf("Lysosome", "Intracellular digestion via hydrolases", "Mainly Animal"),
                        listOf("Chloroplast", "Photosynthesis (light → glucose)", "Plant only"),
                        listOf("Cell Wall", "Cellulose structural support & protection", "Plant only"),
                        listOf("Central Vacuole", "Turgor pressure & water/solute storage", "Plant (large)")
                    ),
                    columnWeights = listOf(1.0f, 1.5f, 0.9f)
                )
            )
        ),
        HandbookSection(
            id = "bio_enzymes",
            category = HandbookCategory.BIOLOGY,
            title = "Human Digestive Enzymes",
            subtitle = "Source organ, substrate, and end products",
            tags = listOf("enzyme", "digestion", "amylase", "pepsin", "trypsin", "lipase"),
            blocks = listOf(
                HandbookBlock.DataTable(
                    headers = listOf("Enzyme", "Source", "Substrate → Product"),
                    rows = listOf(
                        listOf("Salivary Amylase", "Salivary glands", "Starch → Maltose"),
                        listOf("Pepsin", "Stomach (pH ~2)", "Proteins → Polypeptides"),
                        listOf("Pancreatic Amylase", "Pancreas", "Starch → Maltose"),
                        listOf("Trypsin", "Pancreas", "Polypeptides → Peptides"),
                        listOf("Lipase", "Pancreas", "Fats → Fatty acids + Glycerol"),
                        listOf("Maltase", "Small intestine", "Maltose → Glucose + Glucose"),
                        listOf("Lactase", "Small intestine", "Lactose → Glucose + Galactose"),
                        listOf("Sucrase", "Small intestine", "Sucrose → Glucose + Fructose")
                    ),
                    columnWeights = listOf(1.1f, 1.0f, 1.4f)
                )
            )
        ),
        HandbookSection(
            id = "bio_hormones",
            category = HandbookCategory.BIOLOGY,
            title = "Major Endocrine Hormones",
            subtitle = "Gland of origin and physiological effect",
            tags = listOf("hormone", "endocrine", "insulin", "glucagon", "adrenaline", "thyroxine"),
            blocks = listOf(
                HandbookBlock.DataTable(
                    headers = listOf("Hormone", "Gland", "Primary Action"),
                    rows = listOf(
                        listOf("Insulin", "Pancreas (β-cells)", "Lowers blood glucose; promotes glycogen storage"),
                        listOf("Glucagon", "Pancreas (α-cells)", "Raises blood glucose via glycogenolysis"),
                        listOf("Epinephrine", "Adrenal medulla", "Fight-or-flight: raises heart rate & glucose"),
                        listOf("Cortisol", "Adrenal cortex", "Stress response & gluconeogenesis"),
                        listOf("Thyroxine (T₄)", "Thyroid", "Increases basal metabolic rate"),
                        listOf("ADH (Vasopressin)", "Posterior pituitary", "Increases kidney water reabsorption"),
                        listOf("Oxytocin", "Posterior pituitary", "Uterine contractions & milk ejection"),
                        listOf("Growth Hormone", "Anterior pituitary", "Stimulates bone & tissue growth")
                    ),
                    columnWeights = listOf(1.0f, 1.0f, 1.5f)
                )
            )
        ),
        HandbookSection(
            id = "bio_division_genetics",
            category = HandbookCategory.BIOLOGY,
            title = "Mitosis vs. Meiosis & Central Dogma",
            subtitle = "Cell division comparison and gene expression flow",
            tags = listOf("mitosis", "meiosis", "DNA", "RNA", "transcription", "translation", "taxonomy"),
            blocks = listOf(
                HandbookBlock.DataTable(
                    headers = listOf("Property", "Mitosis", "Meiosis"),
                    rows = listOf(
                        listOf("Purpose", "Growth & tissue repair", "Gamete production (sexual)"),
                        listOf("Divisions", "1 division", "2 divisions (I & II)"),
                        listOf("Daughter Cells", "2 identical diploid (2n)", "4 unique haploid (n)"),
                        listOf("Crossing Over", "No", "Yes (Prophase I)")
                    ),
                    columnWeights = listOf(1.0f, 1.2f, 1.2f)
                ),
                HandbookBlock.KeyValueList(
                    items = listOf(
                        "Central Dogma" to "DNA —(Transcription in Nucleus)→ mRNA —(Translation at Ribosome)→ Protein",
                        "Base Pairing (DNA)" to "A = T (2 H-bonds),  G ≡ C (3 H-bonds)",
                        "Base Pairing (RNA)" to "A = U (Uracil replaces Thymine),  G ≡ C",
                        "Taxonomy Hierarchy" to "Domain → Kingdom → Phylum → Class → Order → Family → Genus → Species"
                    )
                )
            )
        ),

        // ─────────────────────────────────────────────────────────────────────
        // 5. SOCIAL STUDIES (Accounting, Economics, Geography, Sociology)
        // ─────────────────────────────────────────────────────────────────────
        HandbookSection(
            id = "soc_accounting",
            category = HandbookCategory.SOCIAL_STUDIES,
            title = "Accounting Equation & Normal Balances",
            subtitle = "Debit vs. Credit rules for financial statements",
            tags = listOf("accounting", "debit", "credit", "assets", "liabilities", "equity", "normal balance"),
            blocks = listOf(
                HandbookBlock.FormulaList(
                    items = listOf(
                        FormulaEntry("Accounting Equation", "Assets = Liabilities + Equity"),
                        FormulaEntry("Net Income", "Net Income = Revenue - Expenses"),
                        FormulaEntry("Expanded Equity", "Equity = Capital + Revenue - Expenses - Drawings")
                    )
                ),
                HandbookBlock.DataTable(
                    headers = listOf("Account Type", "Increase (+)", "Decrease (-)", "Normal Balance"),
                    rows = listOf(
                        listOf("Assets", "Debit", "Credit", "Debit"),
                        listOf("Liabilities", "Credit", "Debit", "Credit"),
                        listOf("Equity / Capital", "Credit", "Debit", "Credit"),
                        listOf("Revenue", "Credit", "Debit", "Credit"),
                        listOf("Expenses", "Debit", "Credit", "Debit"),
                        listOf("Drawings / Dividends", "Debit", "Credit", "Debit")
                    ),
                    columnWeights = listOf(1.3f, 0.8f, 0.8f, 1.0f)
                )
            )
        ),
        HandbookSection(
            id = "soc_economics",
            category = HandbookCategory.SOCIAL_STUDIES,
            title = "Economics Formulas & Market Structures",
            subtitle = "Macroeconomic indicators, elasticity, and competition",
            tags = listOf("economics", "GDP", "GNP", "elasticity", "inflation", "monopoly", "oligopoly"),
            blocks = listOf(
                HandbookBlock.FormulaList(
                    items = listOf(
                        FormulaEntry("GDP (Expenditure)", "GDP = C + I + G + (X - M)", "Consumption + Investment + Gov + Net Exports"),
                        FormulaEntry("GNP", "GNP = GDP + Net Factor Income from Abroad"),
                        FormulaEntry("Price Elasticity", "Ed = (%ΔQd) / (%ΔP)", "|Ed| > 1 Elastic, |Ed| < 1 Inelastic"),
                        FormulaEntry("Inflation Rate", "π = ((CPI₂ - CPI₁) / CPI₁) × 100%"),
                        FormulaEntry("Fisher Equation", "Real Rate ≈ Nominal Rate - Inflation")
                    )
                ),
                HandbookBlock.DataTable(
                    headers = listOf("Market Type", "Firms", "Product", "Pricing Power"),
                    rows = listOf(
                        listOf("Perfect Competition", "Many", "Identical", "Price taker (None)"),
                        listOf("Monopolistic Comp.", "Many", "Differentiated", "Low–Moderate"),
                        listOf("Oligopoly", "Few", "Similar/Diff.", "High (Strategic)"),
                        listOf("Monopoly", "One", "Unique", "Price maker (High)")
                    ),
                    columnWeights = listOf(1.3f, 0.7f, 1.0f, 1.1f)
                )
            )
        ),
        HandbookSection(
            id = "soc_geography",
            category = HandbookCategory.SOCIAL_STUDIES,
            title = "Geography: Atmosphere, Rocks & Map Scale",
            subtitle = "Earth layers, rock cycle, and cartography calculations",
            tags = listOf("geography", "atmosphere", "troposphere", "stratosphere", "rock", "map scale"),
            blocks = listOf(
                HandbookBlock.DataTable(
                    headers = listOf("Atmospheric Layer", "Altitude", "Key Feature"),
                    rows = listOf(
                        listOf("Troposphere", "0–12 km", "Weather, clouds & 75% of air mass"),
                        listOf("Stratosphere", "12–50 km", "Ozone layer (O₃) absorbs UV rays"),
                        listOf("Mesosphere", "50–85 km", "Coldest layer; meteors burn up"),
                        listOf("Thermosphere", "85–600 km", "Auroras & International Space Station"),
                        listOf("Exosphere", "> 600 km", "Outermost transition into space")
                    ),
                    columnWeights = listOf(1.1f, 0.8f, 1.5f)
                ),
                HandbookBlock.FormulaList(
                    items = listOf(
                        FormulaEntry("Map Scale", "Scale = Map Distance / Actual Distance"),
                        FormulaEntry("Contour Interval", "CI = (1 / 2000) × Scale Denominator", "Standard topographic rule")
                    )
                ),
                HandbookBlock.KeyValueList(
                    items = listOf(
                        "Igneous Rocks" to "Cooled magma/lava (e.g., Granite, Basalt, Obsidian)",
                        "Sedimentary Rocks" to "Compacted sediments/fossils (e.g., Limestone, Sandstone, Shale)",
                        "Metamorphic Rocks" to "Altered by heat & pressure (e.g., Marble, Slate, Quartzite)"
                    )
                )
            )
        ),
        HandbookSection(
            id = "soc_sociology",
            category = HandbookCategory.SOCIAL_STUDIES,
            title = "Sociology Core Concepts",
            subtitle = "Foundational social structure and interaction terms",
            tags = listOf("sociology", "norms", "status", "stratification", "mobility", "socialization"),
            blocks = listOf(
                HandbookBlock.KeyValueList(
                    items = listOf(
                        "Socialization" to "Lifelong process of learning culture, norms, and values (Primary: family; Secondary: school/media).",
                        "Norm Hierarchy" to "Folkways (etiquette) → Mores (moral rules) → Taboos (strongest prohibition) → Laws (codified).",
                        "Ascribed vs. Achieved Status" to "Ascribed is assigned at birth (age, heritage); Achieved is earned via effort (degree, career).",
                        "Social Stratification" to "Structured ranking of groups by wealth, power, and prestige (Open class vs. Closed caste).",
                        "Social Mobility" to "Vertical (upward/downward status shift) vs. Horizontal (job change at same tier)."
                    )
                )
            )
        ),

        // ─────────────────────────────────────────────────────────────────────
        // 6. SYMBOLS (Greek Alphabet & Math/Logic Notation)
        // ─────────────────────────────────────────────────────────────────────
        HandbookSection(
            id = "sym_greek",
            category = HandbookCategory.SYMBOLS,
            title = "Greek Alphabet (All 24 Letters)",
            subtitle = "Uppercase, lowercase, name, and common STEM uses",
            tags = listOf("greek", "alpha", "beta", "gamma", "delta", "theta", "lambda", "sigma", "omega"),
            blocks = listOf(
                HandbookBlock.DataTable(
                    headers = listOf("Upper", "Lower", "Name", "Common STEM Usage"),
                    rows = listOf(
                        listOf("Α", "α", "Alpha", "Angle, alpha particle, angular acceleration"),
                        listOf("Β", "β", "Beta", "Angle, beta decay, thermodynamic beta"),
                        listOf("Γ", "γ", "Gamma", "Gamma rays, Lorentz factor, Gamma function"),
                        listOf("Δ", "δ", "Delta", "Change/difference (Δx), Dirac/Kronecker delta"),
                        listOf("Ε", "ε", "Epsilon", "Permittivity (ε₀), small positive value, strain"),
                        listOf("Ζ", "ζ", "Zeta", "Damping ratio, Riemann zeta function"),
                        listOf("Η", "η", "Eta", "Efficiency, dynamic viscosity"),
                        listOf("Θ", "θ", "Theta", "Plane angle, potential temperature"),
                        listOf("Ι", "ι", "Iota", "Imaginary unit (rare), inclusion map"),
                        listOf("Κ", "κ", "Kappa", "Dielectric constant, curvature"),
                        listOf("Λ", "λ", "Lambda", "Wavelength, eigenvalue, decay constant"),
                        listOf("Μ", "μ", "Mu", "Micro (10⁻⁶), friction coeff., population mean"),
                        listOf("Ν", "ν", "Nu", "Frequency, kinematic viscosity, neutrino"),
                        listOf("Ξ", "ξ", "Xi", "Damping factor, extent of reaction"),
                        listOf("Ο", "ο", "Omicron", "Big-O asymptotic notation"),
                        listOf("Π", "π", "Pi", "3.14159…, product operator (Π), osmotic pressure"),
                        listOf("Ρ", "ρ", "Rho", "Density, electrical resistivity, correlation"),
                        listOf("Σ", "σ", "Sigma", "Summation (Σ), standard deviation, stress"),
                        listOf("Τ", "τ", "Tau", "Torque, time constant, shear stress"),
                        listOf("Υ", "υ", "Upsilon", "Upsilon meson"),
                        listOf("Φ", "φ", "Phi", "Golden ratio, magnetic flux, phase angle"),
                        listOf("Χ", "χ", "Chi", "Chi-squared test (χ²), electronegativity"),
                        listOf("Ψ", "ψ", "Psi", "Quantum wave function, water potential"),
                        listOf("Ω", "ω", "Omega", "Ohms (Ω), angular velocity (ω)")
                    ),
                    columnWeights = listOf(0.55f, 0.55f, 0.85f, 2.0f)
                )
            )
        ),
        HandbookSection(
            id = "sym_math_notation",
            category = HandbookCategory.SYMBOLS,
            title = "Mathematical & Logic Notation",
            subtitle = "Set theory, calculus, and logic shorthand",
            tags = listOf("math symbols", "logic", "set", "forall", "exists", "infinity", "integral"),
            blocks = listOf(
                HandbookBlock.DataTable(
                    headers = listOf("Symbol", "Name", "Meaning"),
                    rows = listOf(
                        listOf("∀", "Universal Quantifier", "For all / for every"),
                        listOf("∃", "Existential Quantifier", "There exists at least one"),
                        listOf("∈ / ∉", "Element Of", "Is a member / not a member of a set"),
                        listOf("⊂ / ⊆", "Subset", "Proper subset / subset or equal"),
                        listOf("∪ / ∩", "Union / Intersection", "Combined elements / shared elements"),
                        listOf("∅", "Empty Set", "Set with zero elements"),
                        listOf("⇒ / ⇔", "Implies / Iff", "If…then / If and only if"),
                        listOf("≈ / ≡", "Approx / Congruent", "Approximately equal / identically equal"),
                        listOf("∝", "Proportional To", "Varies directly with"),
                        listOf("∂", "Partial Derivative", "Rate of change w.r.t. one variable"),
                        listOf("∇", "Nabla / Del", "Gradient, divergence, or curl operator"),
                        listOf("∞", "Infinity", "Unbounded quantity")
                    ),
                    columnWeights = listOf(0.8f, 1.1f, 1.7f)
                )
            )
        )
    )

    fun sectionsFor(category: HandbookCategory, query: String = ""): List<HandbookSection> {
        val byCat = sections.filter { it.category == category }
        val q = query.trim().lowercase()
        if (q.isEmpty()) return byCat
        return byCat.filter { sectionMatches(it, q) }
    }

    fun searchAll(query: String): List<HandbookSection> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return sections
        return sections.filter { sectionMatches(it, q) }
    }

    private fun sectionMatches(section: HandbookSection, q: String): Boolean {
        if (section.title.lowercase().contains(q)) return true
        if (section.subtitle.lowercase().contains(q)) return true
        if (section.tags.any { it.lowercase().contains(q) }) return true
        return section.blocks.any { block ->
            when (block) {
                is HandbookBlock.FormulaList -> block.items.any {
                    it.label.lowercase().contains(q) ||
                        it.formula.lowercase().contains(q) ||
                        it.note.lowercase().contains(q)
                }
                is HandbookBlock.DataTable -> block.headers.any { it.lowercase().contains(q) } ||
                    block.rows.any { row -> row.any { cell -> cell.lowercase().contains(q) } }
                is HandbookBlock.KeyValueList -> block.items.any { (k, v) ->
                    k.lowercase().contains(q) || v.lowercase().contains(q)
                }
            }
        }
    }
}
