package com.example.seguver.datos

/** Las 5 categorías de seguridad del enunciado (ver docs/base-de-datos.md, «Enums»). */
enum class Categoria {
    // Las 5 categorias de seguridad
    EXTINTOR, BIE, ALARMA, LUZ_EMERGENCIA, SALIDA;

    companion object {
        /**
         * Reconstruye Categoria desde su nombre en texto, retorna null si la cateorio no existe
         */
        fun desdeNombre(nombre: String?): Categoria? {
            if ( nombre.isNullOrEmpty() ) return null

            // NOTA: it.name nos permite obtener el nombre del valor
            // del enum como string exactamente como esta declarado
            return entries.firstOrNull { it.name.equals(nombre.trim(), ignoreCase = true) }
        }
    }
}
