package com.felixbrucker.gmapsroute.data.parser

import com.squareup.moshi.Moshi
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class GoogleMapsListParserTest {

    private lateinit var server: MockWebServer
    private lateinit var parser: GoogleMapsListParser

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        parser = GoogleMapsListParser(
            okHttpClient = OkHttpClient(),
            moshi = Moshi.Builder().build(),
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `parseSharedText fetches entity list and extracts all places and title`() = runTest {
        val listUrl = server.url("/maps/placelists/list/qFHEOixLQiZFMzTu4Tv23nF5qLbw4w").toString()

        // 1. Response for resolving list URL
        server.enqueue(MockResponse().setResponseCode(200).setBody("OK"))

        // 2. Response for entitylist/getlist API call with full user json body
        val jsonBody = """
            )]}'
            [[["qFHEOixLQiZFMzTu4Tv23nF5qLbw4w",1,[[1]],1,1],4,[2,1,"https://www.google.com/maps/placelists/list/qFHEOixLQiZFMzTu4Tv23nF5qLbw4w"],["Felix","https://lh3.googleusercontent.com/a-/ALV-UjXvqc0PowGMcPx6YP5933jckQ2ijhSOxBlZ0KOTuo_voyhx1ppt","107009958523113510991"],"Argentina","",null,null,[[null,[null,null,"",null,"Av. del Libertador 1902, C1425 Cdad. Autónoma de Buenos Aires, Argentina",[null,null,-34.5826725,-58.4010755],["-7657045833860565767","1024621850181917211"]],"Museo Nacional de Arte Decorativo","",null,null,null,[],[[1],["-7657045833860565767","1024621850181917211"]],[1796148711,457178000],[1796148711,457178000],null,["Felix","https://lh3.googleusercontent.com/a-/ALV-UjXvqc0PowGMcPx6YP5933jckQ2ijhSOxBlZ0KOTuo_voyhx1ppt","107009958523113510991"]],[null,[null,null,"",null,"Humberto 1º 400, C1103 Cdad. Autónoma de Buenos Aires, Argentina",[null,null,-34.6204914,-58.3717481],["-7657021873566976887","8195367513670431665"],"/m/0f1244"],"Plaza Dorrego","",null,null,null,[],[[1],["-7657021873566976887","8195367513670431665"]],[1796126850,684277000],[1796126850,684277000],null,["Felix","https://lh3.googleusercontent.com/a-/ALV-UjXvqc0PowGMcPx6YP5933jckQ2ijhSOxBlZ0KOTuo_voyhx1ppt","107009958523113510991"]],[null,[null,null,"",null,"Bolívar 970, C1066AAT, C1066AAT Cdad. Autónoma de Buenos Aires, Argentina",[null,null,-34.6193062,-58.37282],["-7657021879377438509","8192213105842434178"],"/g/1tf2589y"],"Mercado San Telmo","",null,null,null,[],[[1],["-7657021879377438509","8192213105842434178"]],[1796126821,948557000],[1796126821,948557000],null,["Felix","https://lh3.googleusercontent.com/a-/ALV-UjXvqc0PowGMcPx6YP5933jckQ2ijhSOxBlZ0KOTuo_voyhx1ppt","107009958523113510991"]],[null,[null,null,"",null,"Defensa 320, C1065AAT C1065AAT, Cdad. Autónoma de Buenos Aires, Argentina",[null,null,-34.6114448,-58.371905],["-7657022251709735987","1965224047085179733"],"/m/0f12d2"],"San Telmo Fair","",null,null,null,[],[[1],["-7657022251709735987","1965224047085179733"]],[1796126787,634084000],[1796126787,634084000],null,["Felix","https://lh3.googleusercontent.com/a-/ALV-UjXvqc0PowGMcPx6YP5933jckQ2ijhSOxBlZ0KOTuo_voyhx1ppt","107009958523113510991"]],[null,[null,null,"",null,"Junín 1760, C1113 Cdad. Autónoma de Buenos Aires, Argentina",[null,null,-34.5873639,-58.3929555],["-7657022465259368013","-6838704184949758525"],"/m/0l6v6"],"Recoleta Cemetery","",null,null,null,[],[[1],["-7657022465259368013","-6838704184949758525"]],[1796126724,700152000],[1796126724,700152000],null,["Felix","https://lh3.googleusercontent.com/a-/ALV-UjXvqc0PowGMcPx6YP5933jckQ2ijhSOxBlZ0KOTuo_voyhx1ppt","107009958523113510991"]],[null,[null,null,"",null,"Av. Corrientes 1160, C1043 Cdad. Autónoma de Buenos Aires, Argentina",[null,null,-34.603981,-58.3830642],["-7657022274542167815","-5777620284737565906"],"/g/1tr9pm2k"],"Carrefour Market","",null,null,null,[],[[1],["-7657022274542167815","-5777620284737565906"]],[1796126593,620311000],[1796126593,620311000],null,["Felix","https://lh3.googleusercontent.com/a-/ALV-UjXvqc0PowGMcPx6YP5933jckQ2ijhSOxBlZ0KOTuo_voyhx1ppt","107009958523113510991"]],[null,[null,null,"Mendoza Province, Argentina",null,"Mendoza Province, Argentina",[null,null,-34.5869034,-68.14314139999999],["-7603918560073220099","649178530546219044"],"/m/01jh76"],"Mendoza Province","",null,null,null,[],[[1],["-7603918560073220099","649178530546219044"]],[1795831260,55582000],[1795831260,55582000],null,["Felix","https://lh3.googleusercontent.com/a-/ALV-UjXvqc0PowGMcPx6YP5933jckQ2ijhSOxBlZ0KOTuo_voyhx1ppt","107009958523113510991"]],[null,[null,null,"Puerto Iguazú, Misiones Province, Argentina",null,"Puerto Iguazú, Misiones Province, Argentina",[null,null,-25.596520899999998,-54.575030899999994],["-7712816529870514467","-5424323128611656185"],"/m/072rzg"],"Puerto Iguazú","",null,null,null,[],[[1],["-7712816529870514467","-5424323128611656185"]],[1795831198,316058000],[1795831198,316058000],null,["Felix","https://lh3.googleusercontent.com/a-/ALV-UjXvqc0PowGMcPx6YP5933jckQ2ijhSOxBlZ0KOTuo_voyhx1ppt","107009958523113510991"]],[null,[null,null,"",null,"1013, Talcahuano 426, C1013 Cdad. Autónoma de Buenos Aires, Argentina",[null,null,-34.603583199999996,-58.3852255],["-7657022065400824957","-5487301247294001929"],"/g/11z5cmv2gh"],"MonoambienteBsAs","",null,null,null,[],[[1],["-7657022065400824957","-5487301247294001929"]],[1795546038,666063000],[1795546038,666063000],null,["Felix","https://lh3.googleusercontent.com/a-/ALV-UjXvqc0PowGMcPx6YP5933jckQ2ijhSOxBlZ0KOTuo_voyhx1ppt","107009958523113510991"]]],[],[1791369947,941670000],[1796421840,63649000],9,null,null,null,null,null,null,null,"https://www.google.com/local/content/rap/report?postId\u003dqFHEOixLQiZFMzTu4Tv23nF5qLbw4w\u0026d\u003d286732321\u0026t\u003d13"],"",null,null,null,null,"MTg2MDA3MDg0MA\u003d\u003d"]
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(jsonBody))

        val result = parser.parseSharedText("Check out my list: $listUrl")

        assertEquals("Argentina", result.title)
        assertEquals(9, result.places.size)

        assertEquals("Museo Nacional de Arte Decorativo", result.places[0].name)
        assertEquals(-34.5826725, result.places[0].location.latitude, 0.0001)
        assertEquals(-58.4010755, result.places[0].location.longitude, 0.0001)

        assertEquals("Plaza Dorrego", result.places[1].name)
        assertEquals(-34.6204914, result.places[1].location.latitude, 0.0001)
        assertEquals(-58.3717481, result.places[1].location.longitude, 0.0001)

        assertEquals("Mercado San Telmo", result.places[2].name)
        assertEquals(-34.6193062, result.places[2].location.latitude, 0.0001)
        assertEquals(-58.37282, result.places[2].location.longitude, 0.0001)

        assertEquals("San Telmo Fair", result.places[3].name)
        assertEquals(-34.6114448, result.places[3].location.latitude, 0.0001)
        assertEquals(-58.371905, result.places[3].location.longitude, 0.0001)

        assertEquals("Recoleta Cemetery", result.places[4].name)
        assertEquals(-34.5873639, result.places[4].location.latitude, 0.0001)
        assertEquals(-58.3929555, result.places[4].location.longitude, 0.0001)

        assertEquals("Carrefour Market", result.places[5].name)
        assertEquals(-34.603981, result.places[5].location.latitude, 0.0001)
        assertEquals(-58.3830642, result.places[5].location.longitude, 0.0001)

        assertEquals("Mendoza Province", result.places[6].name)
        assertEquals(-34.5869034, result.places[6].location.latitude, 0.0001)
        assertEquals(-68.1431414, result.places[6].location.longitude, 0.0001)

        assertEquals("Puerto Iguazú", result.places[7].name)
        assertEquals(-25.5965209, result.places[7].location.latitude, 0.0001)
        assertEquals(-54.5750309, result.places[7].location.longitude, 0.0001)

        assertEquals("MonoambienteBsAs", result.places[8].name)
        assertEquals(-34.6035832, result.places[8].location.latitude, 0.0001)
        assertEquals(-58.3852255, result.places[8].location.longitude, 0.0001)
    }
}
