package cz.parma.fit
import android.app.Activity
import android.os.Bundle
import android.widget.TextView
class PermissionsRationaleActivity: Activity() {
  override fun onCreate(savedInstanceState:Bundle?) {
    super.onCreate(savedInstanceState)
    setContentView(TextView(this).apply {
      text="Parma Fit čte z Health Connect pouze vámi povolené kroky, spánek, aktivní kalorie a aktivity. Údaje slouží pouze vašemu osobnímu deníku a neposílají se na server. Oprávnění můžete kdykoli odebrat v nastavení Health Connect."
      textSize=18f; setPadding(36,64,36,36)
    })
  }
}