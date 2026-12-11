package dev.gattiboni.mobiledj.app

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

/** Casca da fase A. A junção (fase C) liga as portas. */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply { text = "mobile_DJ" })
    }
}
