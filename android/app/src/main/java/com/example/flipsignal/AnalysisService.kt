package com.example.flipsignal

import java.util.concurrent.Callable
import java.util.concurrent.Executors

class AnalysisService(private val store: SettingsStore) {
    fun analyze(input: ScanInput): AnalysisReport {
        val settings = store.settings()
        val executor = Executors.newFixedThreadPool(3)
        return try {
            val jobs = Marketplace.values().map { marketplace ->
                Callable {
                    try {
                        val data = when (marketplace) {
                            Marketplace.EBAY -> EbayProvider(store).lookup(input)
                            Marketplace.AMAZON -> AmazonProvider(store).lookup(input)
                            Marketplace.MERCARI -> MercariProvider(store).lookup(input)
                        }
                        ProfitCalculator.analyze(input, settings, marketplace, data)
                    } catch (e: Exception) {
                        MarketAnalysis(
                            marketplace = marketplace,
                            available = false,
                            statusMessage = e.message?.take(500) ?: "Lookup failed.",
                            rating = Rating.UNAVAILABLE
                        )
                    }
                }
            }
            val results = executor.invokeAll(jobs).map { it.get() }
            AnalysisReport(input = input, markets = results)
        } finally {
            executor.shutdownNow()
        }
    }
}
