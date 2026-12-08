/**********************************************************************
 * Copyright (c) by Heiner Jostkleigrewe
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 **********************************************************************/
package de.jost_net.JVerein.Variable;

import java.util.HashMap;
import java.util.Map;
import java.util.Calendar;

import de.jost_net.JVerein.gui.control.JahresvergleichControl;
import de.jost_net.JVerein.util.Geschaeftsjahr;
import de.willuhn.util.ApplicationException;

/** Variablen für die Vorlagen des Geschäftsjahresvergleichs. */
public class JahresvergleichMap
{
  public Map<String, Object> getMap(JahresvergleichControl control,
      Map<String, Object> inMap) throws ApplicationException
  {
    Map<String, Object> map = inMap == null ? new HashMap<>() : inMap;
    try
    {
      map.put("jahresvergleich_aktuell",
          getZeitraumKurz(control, true));
      map.put("jahresvergleich_vorjahr",
          getZeitraumKurz(control, false));
    }
    catch (Exception e)
    {
      throw new ApplicationException(
          "Fehler beim Ermitteln des Jahresvergleichszeitraums.", e);
    }
    return map;
  }

  private String getZeitraumKurz(JahresvergleichControl control,
      boolean aktuell) throws Exception
  {
    Object value = aktuell ? control.getAktuellesJahrInput().getValue()
        : control.getVorjahrInput().getValue();
    int startjahr = ((Number) value).intValue();
    Geschaeftsjahr jahr = new Geschaeftsjahr(startjahr);
    Calendar kalender = Calendar.getInstance();
    kalender.setTime(jahr.getEndeGeschaeftsjahr());
    int endjahr = kalender.get(Calendar.YEAR);
    return startjahr == endjahr ? Integer.toString(startjahr)
        : startjahr + "/" + endjahr;
  }

  public static Map<String, Object> getDummyMap(Map<String, Object> inMap)
  {
    Map<String, Object> map = inMap == null ? new HashMap<>() : inMap;
    map.put("jahresvergleich_aktuell", "2025/26");
    map.put("jahresvergleich_vorjahr", "2024/25");
    return map;
  }
}
