/**********************************************************************
 * Copyright (c) by Heiner Jostkleigrewe
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,  but WITHOUT ANY WARRANTY; without
 *  even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See
 *  the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.  If not,
 * see <http://www.gnu.org/licenses/>.
 **********************************************************************/
package de.jost_net.JVerein.keys;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class JahresvergleichHorizontTest
{
  @Test
  void bietetDieUnterstuetztenHorizonteAn()
  {
    List<Integer> horizonten = Arrays.stream(JahresvergleichHorizont.getList())
        .map(JahresvergleichHorizont::getKey).toList();

    assertEquals(List.of(5, 10, 20), horizonten);
  }

  @Test
  void validiertNurUnterstuetzteHorizonte()
  {
    assertTrue(JahresvergleichHorizont.isValid(5));
    assertTrue(JahresvergleichHorizont.isValid(10));
    assertTrue(JahresvergleichHorizont.isValid(20));
    assertFalse(JahresvergleichHorizont.isValid(0));
    assertFalse(JahresvergleichHorizont.isValid(11));
    assertFalse(JahresvergleichHorizont.isValid(50));
    assertFalse(JahresvergleichHorizont.isValid(100));
  }

  @Test
  void horizontWirdAlsTextUndWertGleichAbgebildet()
  {
    JahresvergleichHorizont horizont = new JahresvergleichHorizont(20);

    assertEquals(20, horizont.getKey());
    assertEquals("20 Geschäftsjahre", horizont.getText());
    assertEquals(horizont, new JahresvergleichHorizont(20));
    assertEquals(horizont.hashCode(), new JahresvergleichHorizont(20).hashCode());
  }
}
