package com.course.schedule

import com.course.schedule.web.NepuWebParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class NepuWebParserTest {

    @Test
    fun parseJcdmFormatsCorrectly() {
        assertEquals(1 to 2, NepuWebParser.parseJcdm("0102"))
        assertEquals(5 to 8, NepuWebParser.parseJcdm("05060708"))
        assertEquals(9 to 12, NepuWebParser.parseJcdm("09101112"))
        assertEquals(5 to 6, NepuWebParser.parseJcdm("5-6"))
        assertEquals(3 to 4, NepuWebParser.parseJcdm("03,04"))
    }

    @Test
    fun parseStudentkbDataCombinedPayload() {
        val payload = """
            {
              "indexResp": {
                "code": 200,
                "rq": "2026-11-28",
                "stillWeek": 12,
                "minzc": 1,
                "maxzc": 20
              },
              "dataResp": {
                "code": 200,
                "issj": true,
                "kbList": [
                  {
                    "kcmc": "工业机器人与PLC控制",
                    "xq": "4",
                    "jcdm": "05060708",
                    "zc": "9",
                    "qsrq": "2026-11-05",
                    "qssj": "14:00",
                    "jssj": "17:30",
                    "jxcdmc": "校区二实验楼411",
                    "teaxms": "徐炜君,刘文龙",
                    "jxbmc": "机器人23-1"
                  },
                  {
                    "kcmc": "工业机器人与PLC控制",
                    "xq": "4",
                    "jcdm": "05060708",
                    "zc": "12",
                    "qsrq": "2026-11-26",
                    "qssj": "14:00",
                    "jssj": "17:30",
                    "jxcdmc": "校区二实验楼411",
                    "teaxms": "徐炜君,刘文龙",
                    "jxbmc": "机器人23-1"
                  },
                  {
                    "kcmc": "科技英语",
                    "xq": "2",
                    "jcdm": "1011",
                    "zc": "12",
                    "qsrq": "2026-11-24",
                    "qssj": "20:00",
                    "jssj": "21:30",
                    "jxcdmc": "ZL-312",
                    "teaxms": "石美祺[主讲]"
                  }
                ]
              }
            }
        """.trimIndent()

        val result = NepuWebParser.parseCombinedPayload(payload)
        assertEquals(LocalDate.of(2026, 9, 7), result.semesterStartMonday)
        assertEquals(2, result.distinctCourseCount)
        assertEquals(2, result.courses.size)

        val plc = result.courses.find { it.name == "工业机器人与PLC控制" }
        assertNotNull(plc)
        assertEquals(4, plc!!.dayOfWeek)
        assertEquals(5, plc.startPeriod)
        assertEquals(8, plc.endPeriod)
        assertEquals(setOf(9, 12), plc.weeks)
        assertEquals("校区二实验楼411", plc.location)
        assertEquals("徐炜君,刘文龙", plc.teacher)
        assertNull(plc.exactStartTime)

        val eng = result.courses.find { it.name == "科技英语" }
        assertNotNull(eng)
        assertEquals("20:00", eng!!.exactStartTime)
        assertEquals("21:30", eng.exactEndTime)
    }

    @Test
    fun parseStudentkbIndexFallbackFormat() {
        val innerKbList = """
            [
              {
                "0506": [
                  {
                    "dm": "evt-1",
                    "kcmc": "智能电气设计（校企）",
                    "xq": "1",
                    "jcdm": "0506",
                    "zc": "12",
                    "skrq": "2026-11-23",
                    "qssj": "14:00",
                    "jssj": "15:35",
                    "jxcdmc": "ZL-302",
                    "teaxms": "李占友"
                  }
                ]
              },
              {}, {}, {}, {}, {}, {}
            ]
        """.trimIndent()

        val payload = org.json.JSONObject().apply {
            put("indexResp", org.json.JSONObject().apply {
                put("code", 200)
                put("rq", "2026-11-28")
                put("stillWeek", 12)
                put("maxzc", 20)
                put("kbList", innerKbList)
            })
        }.toString()

        val result = NepuWebParser.parseCombinedPayload(payload)
        assertEquals(LocalDate.of(2026, 9, 7), result.semesterStartMonday)
        assertEquals(1, result.courses.size)
        val c = result.courses.first()
        assertEquals("智能电气设计（校企）", c.name)
        assertEquals(1, c.dayOfWeek)
        assertEquals(5, c.startPeriod)
        assertEquals(6, c.endPeriod)
        assertEquals(setOf(12), c.weeks)
        assertEquals("ZL-302", c.location)
        assertEquals("李占友", c.teacher)
    }
}
