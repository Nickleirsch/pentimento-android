package com.nickleirsch.pentimento

import android.app.Application
import com.nickleirsch.pentimento.data.PentimentoDatabase
import com.nickleirsch.pentimento.data.PoemRepository

class PentimentoApp : Application() {
    val repository: PoemRepository by lazy { PoemRepository(PentimentoDatabase.get(this)) }
}
