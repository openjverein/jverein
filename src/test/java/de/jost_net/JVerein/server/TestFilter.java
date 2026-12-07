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
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.io.File;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.JVereinPlugin;
import de.jost_net.JVerein.Queries.SpendenbescheinigungQuery;
import de.jost_net.JVerein.keys.Abrechnungsmodi;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.keys.Kontoart;
import de.jost_net.JVerein.rmi.JVereinDBObject;
import de.jost_net.JVerein.rmi.JVereinDBService;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.datasource.rmi.ResultSetExtractor;
import de.willuhn.jameica.messaging.MessagingFactory;
import de.willuhn.jameica.messaging.MessagingQueue;
import de.willuhn.jameica.plugin.Manifest;
import de.willuhn.jameica.plugin.Plugin;
import de.willuhn.jameica.plugin.PluginLoader;
import de.willuhn.jameica.services.ClassService;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.ApplicationCallback;
import de.willuhn.jameica.system.Config;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.ClassFinder;
import de.willuhn.util.MultipleClassLoader;
import de.willuhn.util.ProgressMonitor;
import de.willuhn.util.Settings;

public class TestFilter
{

  private static MockedStatic<Application> application;

  private static MockedConstruction<Settings> settings;

  @BeforeAll
  static synchronized void init() throws Exception
  {
    System.setProperty(TestJVereinDBService.class.getName() + ".uppercase",
        "true");

    settings = Mockito.mockConstruction(Settings.class);

    File pluginXml = new File("plugin.xml").getAbsoluteFile();

    if (!pluginXml.isFile())
      throw new IllegalStateException(
          "plugin.xml nicht gefunden: " + pluginXml);

    Manifest manifest = new Manifest(pluginXml);

    application = Mockito.mockStatic(Application.class);

    PluginLoader pluginLoader = mock(PluginLoader.class);
    Plugin plugin = mock(Plugin.class);
    when(pluginLoader.getPlugin(JVereinPlugin.class)).thenReturn(plugin);
    when(plugin.getManifest()).thenReturn(manifest);
    application.when(Application::getPluginLoader).thenReturn(pluginLoader);

    MessagingFactory messagingFactory = mock(MessagingFactory.class);
    MessagingQueue messagingQueue = mock(MessagingQueue.class);
    when(messagingFactory.getMessagingQueue(anyString()))
        .thenReturn(messagingQueue);
    application.when(Application::getMessagingFactory)
        .thenReturn(messagingFactory);

    ApplicationCallback callback = mock(ApplicationCallback.class);
    ProgressMonitor monitor = mock(ProgressMonitor.class);
    when(callback.getStartupMonitor()).thenReturn(monitor);
    application.when(Application::getCallback).thenReturn(callback);

    MultipleClassLoader loader = new MultipleClassLoader();
    loader.addClassloader(AbstractH2Test.class.getClassLoader());
    application.when(Application::getClassLoader).thenReturn(loader);

    Config config = mock(Config.class);
    application.when(Application::getConfig).thenReturn(config);

    new ClassService().prepareClasses(manifest);
  }

  @AfterAll
  static void cleanUp()
  {
    try
    {
      if (application != null)
      {
        application.close();
      }
    }
    finally
    {
      if (settings != null)
      {
        settings.close();
      }
    }
  }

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
      when(dbService.execute(anyString(), any(Object[].class),
          any(ResultSetExtractor.class))).thenReturn(new ArrayList<Long>());
      einstellungen.when(Einstellungen::getDBService).thenReturn(dbService);

      ClassFinder finder = Application.getClassLoader().getClassFinder();

      Class<? extends JVereinDBObject>[] classes = finder
          .findImplementors(JVereinDBObject.class);

      Map<Class<? extends JVereinDBObject>, JVereinDBObject> filterObjects = new HashMap<>();

      for (Class<? extends JVereinDBObject> clazz : classes)
      {
        JVereinDBObject obj = clazz.getDeclaredConstructor().newInstance();

        filterObjects.put(obj.getType(), obj);
      }
      Field field = Einstellungen.class.getDeclaredField("FILTER_OBJECTS");
      field.setAccessible(true);

      // Map<Class<? extends JVereinDBObject>, JVereinDBObject> filterObjects =
      // (Map<Class<? extends JVereinDBObject>, JVereinDBObject>) field
      // .get(null);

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

      case TEXT:
        return filter.getDefault();

      case INTEGER:
        return Integer.valueOf(1);
      case BETRAG:
      case BIGDECIMAL:
        return BigDecimal.valueOf(1);

      default:
        return filter.getDefault();
    }
  }
}
