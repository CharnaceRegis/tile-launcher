package com.tilelauncher.data

/** Une lecture réussie est copiée par [save] ; ratée, elle cède la place à [copy] quand il y en a une. */
fun <T> recoverIcon(fresh: T, failed: Boolean, save: (T) -> Unit, copy: () -> T?): T =
    if (failed) copy() ?: fresh else fresh.also(save)
