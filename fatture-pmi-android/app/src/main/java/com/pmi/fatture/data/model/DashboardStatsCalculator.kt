package com.pmi.fatture.data.model

import java.math.BigDecimal
import java.time.LocalDate

/** Calcoli puri per la dashboard — testabili senza Room/Retrofit. */
object DashboardStatsCalculator {

    fun fromInvoicesAndPurchases(
        anno: Int,
        invoices: List<Fattura>,
        purchases: List<DocumentoFornitore>,
        clientiCount: Int
    ): DashboardStats {
        val yearInvoices = invoices.filter { it.anno == anno }
        val yearPurchases = purchases.filter { purchase ->
            runCatching { LocalDate.parse(purchase.data).year == anno }.getOrDefault(false)
        }
        return DashboardStats(
            fattureAnno = yearInvoices.size,
            fatturato = yearInvoices.fold(BigDecimal.ZERO) { total, invoice -> total.add(invoice.totale) },
            incassato = yearInvoices.filter { it.stato == "PAGATA" }
                .fold(BigDecimal.ZERO) { total, invoice -> total.add(invoice.totale) },
            fattureAperte = yearInvoices.count { it.stato != "PAGATA" },
            daPagareFornitori = unpaidSupplierTotal(yearPurchases),
            clienti = clientiCount
        )
    }

    fun unpaidSupplierTotal(purchases: List<DocumentoFornitore>): BigDecimal =
        purchases
            .filter { it.pagataIl == null }
            .fold(BigDecimal.ZERO) { total, purchase -> total.add(purchase.totale) }
}
