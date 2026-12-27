package com.ddownloader.app
import org.junit.Assert.*
import org.junit.Test
class PolishPaletteSprint2Test {
    @Test fun accentsHaveReadableContrastOnDefaultSurfaces(){
        val keys=listOf("Downloads","Browser","Files","Connect","Privacy","Notifications","Settings","Documents")
        for(key in keys){
            assertTrue(key,PolishPaletteSprint2.contrast(PolishPaletteSprint2.color(key,false),0xFFFFFFFF)>=4.5)
            assertTrue(key,PolishPaletteSprint2.contrast(PolishPaletteSprint2.color(key,true),0xFF111D2D)>=4.5)
        }
    }
    @Test fun accentsAreDistinctAndCaseInsensitive(){
        val keys=listOf("Downloads","Browser","Files","Connect")
        assertEquals(4,keys.map{PolishPaletteSprint2.color(it,false)}.toSet().size)
        assertEquals(PolishPaletteSprint2.color("FILES",false),PolishPaletteSprint2.color("files",false))
        assertNotEquals(PolishPaletteSprint2.color("files",false),PolishPaletteSprint2.color("files",true))
    }
}
