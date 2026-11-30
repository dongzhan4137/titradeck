package com.titradeck.app.chemistry

enum class PeriodicColorGroup(val label: String) {
    NONMETAL("非金属"), METAL("金属"), NOBLE_GAS("稀有气体")
}

/** Classification used by the school-textbook periodic table. */
val Element.periodicCategory: String
    get() = when (symbol) {
        "Ge", "Sb", "Po" -> "金属"
        else -> category
    }

val Element.periodicColorGroup: PeriodicColorGroup
    get() = when (periodicCategory) {
        "稀有气体" -> PeriodicColorGroup.NOBLE_GAS
        "非金属", "卤素", "类金属" -> PeriodicColorGroup.NONMETAL
        else -> PeriodicColorGroup.METAL
    }

/** Elements for which every known isotope is radioactive. */
val Element.hasNoStableIsotopes: Boolean
    get() = atomicNumber == 43 || atomicNumber == 61 || atomicNumber >= 83

/** School tables conventionally leave bismuth unmarked. */
val Element.isRadioactiveInSchoolTable: Boolean
    get() = hasNoStableIsotopes && atomicNumber != 83
