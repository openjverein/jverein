/**********************************************************************
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 **********************************************************************/
package de.jost_net.JVerein.gui.control;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Calendar;
import java.util.Date;

import org.junit.jupiter.api.Test;

class AbrechnungSEPAControlTest
{

  @Test
  void erkenntAbweichendenAbrechnungsmonat()
  {
    assertTrue(AbrechnungSEPAControl
        .isAbrechnungsmonatStichtagMismatch(date(2026, Calendar.AUGUST, 1),
            1));
  }

  @Test
  void erkenntUebereinstimmendenAbrechnungsmonat()
  {
    assertFalse(AbrechnungSEPAControl
        .isAbrechnungsmonatStichtagMismatch(date(2026, Calendar.AUGUST, 31),
            8));
  }

  @Test
  void ohneStichtagKeineAbweichung()
  {
    assertFalse(AbrechnungSEPAControl
        .isAbrechnungsmonatStichtagMismatch(null, 8));
  }

  private Date date(int jahr, int monat, int tag)
  {
    Calendar kalender = Calendar.getInstance();
    kalender.clear();
    kalender.set(jahr, monat, tag);
    return kalender.getTime();
  }
}
