package com.tilelauncher.data

/**
 * Taux de sous-échantillonnage d'une image dont le grand côté vaut [longest] : au décodage, il reste
 * au moins deux fois [targetMax]. Cible nulle ou négative : image entière.
 */
fun sampleSize(longest: Int, targetMax: Int): Int =
    if (targetMax <= 0) 1 else (longest / (targetMax * 2)).coerceAtLeast(1)
