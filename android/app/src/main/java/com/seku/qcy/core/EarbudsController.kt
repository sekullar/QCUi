package com.seku.qcy.core

import kotlinx.coroutines.flow.StateFlow

/**
 * Arayüzün kulaklıkla konuştuğu tek nokta.
 *
 * - Tüm durum [state] içinden okunur; arayüz durumu kendisi tutmaz (iyimser güncellemeyi
 *   arka uç yapar: eylem gönderilince state hemen yeni değeri gösterir, cihaz reddederse geri alır).
 * - Metotlar ana iş parçacığından çağrılabilir, hemen döner.
 * - Uygulamada iki gerçekleme var: [FakeEarbudsController] (tasarım/önizleme) ve gerçek BLE sürümü.
 */
interface EarbudsController {
    val state: StateFlow<AppState>

    /** Yakındaki QCY cihazlarını aramaya başlar (izinler verilmiş olmalı). */
    fun startScan()
    fun stopScan()

    fun connect(deviceId: String)
    fun disconnect()

    /** Pil/ayar durumlarını yeniden ister (ör. ekrana dönünce, aşağı çekip yenileyince). */
    fun refresh()

    fun perform(action: PanelAction)

    /** Hata mesajı gösterildi, temizle. */
    fun clearError()
}
