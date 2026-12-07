/**********************************************************************
 * Copyright (c) by Heiner Jostkleigrewe
 * This program is free software: you can redistribute it and/or modify it under the terms of the 
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the 
 * License, or (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,  but WITHOUT ANY WARRANTY; without 
 *  even the implied warranty of  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See 
 *  the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.  If not, 
 * see <http://www.gnu.org/licenses/>.
 * 
 * heiner@jverein.de
 * www.jverein.de
 **********************************************************************/
package de.jost_net.JVerein.server;

import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Queries.SpendenbescheinigungQuery;
import de.jost_net.JVerein.gui.dialogs.EigenschaftenAuswahlParameter;
import de.jost_net.JVerein.keys.Abrechnungsmodi;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.keys.Kontoart;
import de.jost_net.JVerein.rmi.JVereinDBObject;
import de.jost_net.JVerein.rmi.JVereinDBService;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.datasource.rmi.ResultSetExtractor;
import de.willuhn.util.ApplicationException;

public class TestFilter extends AbstractJVereinTest
{

  @Test
  void testSupportedFiltersMatchGetList() throws Exception
  {
    try (MockedConstruction<SpendenbescheinigungQuery> queryConstruction = Mockito
        .mockConstruction(SpendenbescheinigungQuery.class, (mock, context) -> {
          when(mock.get()).thenReturn(new ArrayList<>());
        }); MockedStatic<Einstellungen> einstellungen = Mockito
            .mockStatic(Einstellungen.class))
    {
      einstellungen.when(() -> Einstellungen.getEinstellung(any()))
          .thenAnswer(invocation -> invocation.getArgument(0)
              == Einstellungen.Property.BEITRAGSMODEL ? 1 : true);

      JVereinDBService dbService = mock(JVereinDBService.class);
      DBIterator<Sollbuchung> sollbuchungen = mock(DBIterator.class);
      Mockito.doReturn(sollbuchungen).when(dbService)
          .createList(Sollbuchung.class);
      Mockito.doAnswer(invocation -> mock(DBIterator.class)).when(dbService)
          .createList(any());
      when(dbService.execute(anyString(), any(Object[].class),
          any(ResultSetExtractor.class))).thenReturn(new ArrayList<Long>());
      einstellungen.when(Einstellungen::getDBService)
          .thenReturn(dbService);

      Class<? extends JVereinDBObject>[] classes = getJVereinDBObjectClasses();

      Map<Class<? extends JVereinDBObject>, JVereinDBObject> filterObjects = new HashMap<>();

      for (Class<? extends JVereinDBObject> clazz : classes)
      {
        JVereinDBObject obj = clazz.getDeclaredConstructor().newInstance();

        filterObjects.put(obj.getType(), obj);
      }

      for (Map.Entry<Class<? extends JVereinDBObject>, JVereinDBObject> entry : filterObjects
          .entrySet())
      {

        JVereinDBObject obj = Mockito.spy(entry.getValue());

        Mockito.doReturn(Mockito.mock(DBIterator.class)).when(obj).getList();

        Set<Filter> supportedFilters = obj.getSupportedFilters();

        for (Filter filter : Filter.values())
        {
          boolean supported = supportedFilters.contains(filter);

          try
          {
            obj.getList(Map.of(filter, getFilterValue(filter)));

            if (!supported)
            {
              fail("Filter " + filter + " wird von "
                  + entry.getKey().getSimpleName()
                  + " implementiert, ist aber nicht in getSupportedFilters() in "
                  + obj.getClass() + " enthalten");
            }
          }
          catch (ApplicationException e)
          {
            if (supported)
            {
              fail("Filter " + filter + " ist in getSupportedFilters() in "
                  + obj.getClass()
                  + " enthalten, wird aber nicht implementiert", e);
            }
          }
        }
      }
    }
  }

  private Object getFilterValue(Filter filter)
  {
    if (filter.getDbObject() != null)
    {
      return Mockito.mock(filter.getDbObject());
    }

    if (filter.getArray() != null && filter.getArray().length > 0)
    {
      return filter.getArray()[0];
    }

    switch (filter.getArt())
    {
      case SELECT:
        if (filter == Filter.ABRECHNUNGSLAUF_MODUS)
        {
          return new Abrechnungsmodi(Abrechnungsmodi.KEINBEITRAG);
        }
        if (filter == Filter.KONTOART)
        {
          return Kontoart.GELD;
        }
        return filter.getDefault();
      case CHECKBOX:
        return Boolean.TRUE;
      case DATE:
        return new Date();

      case EIGENSCHAFTEN:
        return new EigenschaftenAuswahlParameter();

      case TEXT:
        return filter.getDefault();

      case INTEGER:
        return Integer.valueOf(1);
      case BETRAG:
        return "1";
      case BIGDECIMAL:
        return BigDecimal.valueOf(1);

      default:
        return filter.getDefault();
    }
  }
}
