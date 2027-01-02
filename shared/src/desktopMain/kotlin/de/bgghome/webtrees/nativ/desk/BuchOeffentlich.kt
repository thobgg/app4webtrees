package de.bgghome.webtrees.nativ.desk


internal fun BuchDaten.fuer(s: Sichtbarkeit): BuchDaten {
    if (s == Sichtbarkeit.Alle) return this
    val f = SichtFilter(s, details.values.associate { it.person.xref to it.facts })
    return BuchDaten(ahnen.mapValues { (_, a) -> AhnenEintrag(f.person(a.person), a.hatEltern, a.geschwister?.map(f::person)) },
        details.mapValues { f.detail(it.value) }, bilder)
}

internal fun NachfahrenDaten.fuer(s: Sichtbarkeit): NachfahrenDaten {
    if (s == Sichtbarkeit.Alle) return this
    val f = SichtFilter(s, details.values.associate { it.person.xref to it.facts })
    return NachfahrenDaten(wurzel, details.mapValues { f.detail(it.value) }, bilder)
}

internal fun FamilienDaten.fuer(s: Sichtbarkeit): FamilienDaten {
    if (s == Sichtbarkeit.Alle) return this
    val f = SichtFilter(s, baum.individuals.mapValues { it.value.facts })
    return FamilienDaten(f.baum(baum), bilder, haeuser)
}
