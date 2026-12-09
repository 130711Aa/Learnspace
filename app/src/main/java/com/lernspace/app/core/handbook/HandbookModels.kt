package com.lernspace.app.core.handbook

/**
 * Subject categories available inside the Learnspace Handbook.
 */
enum class HandbookCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val accentColorHex: Long
) {
    CHEMISTRY(
        id = "chemistry",
        title = "Chemistry",
        subtitle = "Periodic Table, Ions & Stoichiometry",
        accentColorHex = 0xFF0EA5E9
    ),
    MATHEMATICS(
        id = "mathematics",
        title = "Mathematics",
        subtitle = "Trigonometry, Calculus, Algebra & Geometry",
        accentColorHex = 0xFF2563EB
    ),
    PHYSICS(
        id = "physics",
        title = "Physics",
        subtitle = "Constants, SI Prefixes, Mechanics & E&M",
        accentColorHex = 0xFF8B5CF6
    ),
    BIOLOGY(
        id = "biology",
        title = "Biology",
        subtitle = "Cells, Enzymes, Hormones & Genetics",
        accentColorHex = 0xFF10B981
    ),
    SOCIAL_STUDIES(
        id = "social_studies",
        title = "Social Studies",
        subtitle = "Accounting, Economics, Geography & Sociology",
        accentColorHex = 0xFFF59E0B
    ),
    SYMBOLS(
        id = "symbols",
        title = "Symbols",
        subtitle = "Greek Alphabet & Math Notation",
        accentColorHex = 0xFFEC4899
    )
}

/**
 * IUPAC chemical element family categories for color-coding and filtering.
 */
enum class ElementCategory(
    val label: String,
    val lightBgHex: Long,
    val darkBgHex: Long,
    val accentHex: Long
) {
    ALKALI_METAL(
        label = "Alkali Metals",
        lightBgHex = 0xFFFEE2E2,
        darkBgHex = 0xFF451A1A,
        accentHex = 0xFFEF4444
    ),
    ALKALINE_EARTH(
        label = "Alkaline Earth",
        lightBgHex = 0xFFFFEDD5,
        darkBgHex = 0xFF432512,
        accentHex = 0xFFF97316
    ),
    TRANSITION_METAL(
        label = "Transition Metals",
        lightBgHex = 0xFFFEF3C7,
        darkBgHex = 0xFF3F3011,
        accentHex = 0xFFD97706
    ),
    POST_TRANSITION(
        label = "Post-Transition",
        lightBgHex = 0xFFD1FAE5,
        darkBgHex = 0xFF123B2B,
        accentHex = 0xFF10B981
    ),
    METALLOID(
        label = "Metalloids",
        lightBgHex = 0xFFCCFBF1,
        darkBgHex = 0xFF113936,
        accentHex = 0xFF14B8A6
    ),
    REACTIVE_NONMETAL(
        label = "Nonmetals",
        lightBgHex = 0xFFDBEAFE,
        darkBgHex = 0xFF172D4F,
        accentHex = 0xFF3B82F6
    ),
    HALOGEN(
        label = "Halogens",
        lightBgHex = 0xFFE0E7FF,
        darkBgHex = 0xFF21244D,
        accentHex = 0xFF6366F1
    ),
    NOBLE_GAS(
        label = "Noble Gases",
        lightBgHex = 0xFFF3E8FF,
        darkBgHex = 0xFF341E4A,
        accentHex = 0xFFA855F7
    ),
    LANTHANIDE(
        label = "Lanthanides",
        lightBgHex = 0xFFFCE7F3,
        darkBgHex = 0xFF471B35,
        accentHex = 0xFFEC4899
    ),
    ACTINIDE(
        label = "Actinides",
        lightBgHex = 0xFFFFE4E6,
        darkBgHex = 0xFF481722,
        accentHex = 0xFFF43F5E
    )
}

/**
 * Full metadata for a single chemical element in the Periodic Table.
 */
data class PeriodicElement(
    val atomicNumber: Int,
    val symbol: String,
    val name: String,
    val atomicMass: String,
    val category: ElementCategory,
    val group: Int?,
    val period: Int,
    val block: String,
    val electronConfig: String,
    val standardState: String,
    val electronegativity: String,
    val gridRow: Int,
    val gridCol: Int,
    val summary: String
)

/**
 * Single formula entry inside a FormulaList block.
 */
data class FormulaEntry(
    val label: String,
    val formula: String,
    val note: String = ""
)

/**
 * Structured content block rendered inside a HandbookSectionCard.
 */
sealed class HandbookBlock {
    data class FormulaList(
        val items: List<FormulaEntry>
    ) : HandbookBlock()

    data class DataTable(
        val headers: List<String>,
        val rows: List<List<String>>,
        val columnWeights: List<Float>? = null
    ) : HandbookBlock()

    data class KeyValueList(
        val items: List<Pair<String, String>>
    ) : HandbookBlock()
}

/**
 * A self-contained reference topic section inside a Handbook category.
 */
data class HandbookSection(
    val id: String,
    val category: HandbookCategory,
    val title: String,
    val subtitle: String,
    val tags: List<String>,
    val blocks: List<HandbookBlock>
)
