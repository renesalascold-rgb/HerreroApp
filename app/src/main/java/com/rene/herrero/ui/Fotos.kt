package com.rene.herrero.ui

import com.rene.herrero.R
import com.rene.herrero.model.StepKind

/**
 * Fotos de la app, hechas en Higgsfield a partir de los planos de cada mueble (ver art/FOTOS.md).
 */
object Fotos {
    private val muebles: Map<String, Int> = mapOf(
        "mesa_comedor" to R.drawable.foto_mesa_comedor,
        "mesa_marco" to R.drawable.foto_mesa_marco,
        "escritorio" to R.drawable.foto_escritorio,
        "escritorio_l" to R.drawable.foto_escritorio_l,
        "mesa_centro" to R.drawable.foto_mesa_centro,
        "mesa_bistro" to R.drawable.foto_mesa_bistro,
        "mesa_c" to R.drawable.foto_mesa_c,
        "barra" to R.drawable.foto_barra,
        "mesa_asador" to R.drawable.foto_mesa_asador,
        "mesa_extensible" to R.drawable.foto_mesa_extensible,
        "mesa_centro_extensible" to R.drawable.foto_mesa_centro_extensible,
        "escritorio_extension" to R.drawable.foto_escritorio_extension,
        "escritorio_ajustable" to R.drawable.foto_escritorio_ajustable,
        "mesa_dibujo" to R.drawable.foto_mesa_dibujo,
        "mesa_centro_elevable" to R.drawable.foto_mesa_centro_elevable,
        "mesa_giratoria" to R.drawable.foto_mesa_giratoria,
        "silla" to R.drawable.foto_silla,
        "banco" to R.drawable.foto_banco,
        "banca_marco" to R.drawable.foto_banca_marco,
        "banco_alto" to R.drawable.foto_banco_alto,
        "taburete_redondo" to R.drawable.foto_taburete_redondo,
        "banco_giratorio" to R.drawable.foto_banco_giratorio,
        "banca_cajon" to R.drawable.foto_banca_cajon,
        "librero" to R.drawable.foto_librero,
        "estante_industrial" to R.drawable.foto_estante_industrial,
        "consola" to R.drawable.foto_consola,
        "buro" to R.drawable.foto_buro,
        "buro_cajon" to R.drawable.foto_buro_cajon,
        "cajonera" to R.drawable.foto_cajonera,
        "comoda" to R.drawable.foto_comoda,
        "archivero" to R.drawable.foto_archivero,
        "mueble_tv_cajones" to R.drawable.foto_mueble_tv_cajones,
        "zapatera_puertas" to R.drawable.foto_zapatera_puertas,
        "credenza" to R.drawable.foto_credenza,
        "alacena_corrediza" to R.drawable.foto_alacena_corrediza,
        "vitrina" to R.drawable.foto_vitrina,
        "locker" to R.drawable.foto_locker,
        "mueble_bano_puertas" to R.drawable.foto_mueble_bano_puertas,
        "mueble_lavabo" to R.drawable.foto_mueble_lavabo,
        "gabinete_cocina" to R.drawable.foto_gabinete_cocina,
        "base_cama" to R.drawable.foto_base_cama,
        "base_cama_cajones" to R.drawable.foto_base_cama_cajones,
        "cama_nido" to R.drawable.foto_cama_nido,
        "carrito_servicio" to R.drawable.foto_carrito_servicio,
        "carrito_bar" to R.drawable.foto_carrito_bar,
        "carro_herramientas" to R.drawable.foto_carro_herramientas,
        "isla_movil" to R.drawable.foto_isla_movil,
        "carrito_taller" to R.drawable.foto_carrito_taller,
        "carrito_lena" to R.drawable.foto_carrito_lena,
        "base_movil" to R.drawable.foto_base_movil,
        "banco_trabajo" to R.drawable.foto_banco_trabajo,
        "banco_trabajo_cajones" to R.drawable.foto_banco_trabajo_cajones,
        "banco_trabajo_ajustable" to R.drawable.foto_banco_trabajo_ajustable,
        "perchero_arbol" to R.drawable.foto_perchero_arbol,
        "perchero_pared" to R.drawable.foto_perchero_pared,
        "soporte_tv" to R.drawable.foto_soporte_tv,
        "barandal" to R.drawable.foto_barandal,
        "pergola" to R.drawable.foto_pergola,
        "puerta_granero" to R.drawable.foto_puerta_granero,
        "porton_corredizo" to R.drawable.foto_porton_corredizo,
    )

    /** Foto del mueble terminado, o null si no tiene. */
    fun mueble(id: String?): Int? = muebles[id]

    /** Foto de cada tema de la guía. */
    fun guia(id: String): Int = when (id) {
        "seguridad" -> R.drawable.guia_seguridad
        "procesos" -> R.drawable.guia_procesos
        "electrodos" -> R.drawable.guia_electrodos
        "tecnica" -> R.drawable.guia_tecnica
        "armado" -> R.drawable.guia_armado
        "minimalista" -> R.drawable.guia_minimalista
        "acabado" -> R.drawable.guia_acabado
        "herramientas" -> R.drawable.guia_herramientas
        "mecanismos" -> R.drawable.guia_mecanismos
        "glosario" -> R.drawable.guia_glosario
        else -> R.drawable.guia_ajuste
    }

    /** Foto de la tarea de cada paso de armado; null si el dibujo 3D lo explica mejor. */
    fun paso(kind: StepKind): Int? = when (kind) {
        StepKind.CORTAR -> R.drawable.paso_cortar
        StepKind.PREPARAR -> R.drawable.paso_preparar
        StepKind.PUNTEAR -> R.drawable.paso_puntear
        StepKind.ESCUADRAR -> R.drawable.guia_armado
        StepKind.SOLDAR -> R.drawable.guia_tecnica
        StepKind.ESMERILAR -> R.drawable.paso_esmerilar
        StepKind.MONTAR -> R.drawable.paso_montar
        StepKind.ACABADO -> R.drawable.guia_acabado
        StepKind.OTRO -> null
    }
}
