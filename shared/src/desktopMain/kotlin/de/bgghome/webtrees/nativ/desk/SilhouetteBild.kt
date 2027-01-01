package de.bgghome.webtrees.nativ.desk

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAwtImage

/** Silhouette als Bild fuer Druck und PDF (Stammtafel): dieselbe Zeichnung wie am Bildschirm, [px] Pixel im Quadrat. */
fun silhouetteBild(sex: String, jh: Int?, px: Int, farben: SilhouettenFarben = silhouettenFarben(sex)): java.awt.image.BufferedImage {
    val bild = androidx.compose.ui.graphics.ImageBitmap(px, px)
    val leinwand = androidx.compose.ui.graphics.Canvas(bild)
    androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
        androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr, leinwand, Size(px.toFloat(), px.toFloat()),
    ) {
        drawRect(farben.grund)
        silhouetteMalen(sex, jh, farben)
    }
    return bild.toAwtImage()
}
