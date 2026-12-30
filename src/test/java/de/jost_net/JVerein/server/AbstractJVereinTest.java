package de.jost_net.JVerein.server;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.File;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import de.jost_net.JVerein.JVereinPlugin;
import de.jost_net.JVerein.rmi.JVereinDBObject;
import de.willuhn.jameica.messaging.MessagingFactory;
import de.willuhn.jameica.messaging.MessagingQueue;
import de.willuhn.jameica.plugin.Manifest;
import de.willuhn.jameica.plugin.Plugin;
import de.willuhn.jameica.plugin.PluginLoader;
import de.willuhn.jameica.services.ClassService;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.ApplicationCallback;
import de.willuhn.jameica.system.Config;
import de.willuhn.util.ClassFinder;
import de.willuhn.util.MultipleClassLoader;
import de.willuhn.util.ProgressMonitor;
import de.willuhn.util.Settings;

@ResourceLock("JVerein-Application")
public abstract class AbstractJVereinTest
{
  protected static MockedStatic<Application> application;

  private static MockedConstruction<Settings> settings;

  @BeforeAll
  static synchronized void initApplication() throws Exception
  {
    settings = Mockito.mockConstruction(Settings.class, (mock, context) -> {
      Mockito.when(mock.getString(Mockito.anyString(), Mockito.anyString()))
          .thenAnswer(invocation -> invocation.getArgument(1));
    });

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
    loader.addClassloader(AbstractJVereinTest.class.getClassLoader());
    application.when(Application::getClassLoader).thenReturn(loader);

    Config config = mock(Config.class);
    when(config.getLogLevel()).thenReturn("INFO");
    application.when(Application::getConfig).thenReturn(config);

    new ClassService().prepareClasses(manifest);
  }

  @AfterAll
  static void cleanUpApplication()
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

  @SuppressWarnings("unchecked")
  protected static Class<? extends JVereinDBObject>[] getJVereinDBObjectClasses()
      throws ClassNotFoundException
  {
    ClassFinder finder = Application.getClassLoader().getClassFinder();
    return finder.findImplementors(JVereinDBObject.class);
  }
}
