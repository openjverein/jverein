package de.jost_net.JVerein.server;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.rmi.RemoteException;
import java.sql.Connection;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.rmi.DBSupport;
import de.jost_net.JVerein.rmi.JVereinDBService;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.BackgroundTask;
import de.willuhn.jameica.system.Settings;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.ProgressMonitor;

public class MigratDatabase
{
  public static void start(DBSupport target) throws ApplicationException
  {
    Application.getController().start(new BackgroundTask()
    {
      @Override
      public void run(ProgressMonitor monitor) throws ApplicationException
      {
        JVereinDBService sourceService = null;
        JVereinDBService targetService = null;
        try
        {
          sourceService = Einstellungen.getDBService();

          if (sourceService.getDriver().isSameDatabase(target))
          {
            throw new ApplicationException(
                "Quell- und Zieldatenbank sind identisch. Eine Migration ist nicht notwendig.");
          }

          targetService = new JVereinDBServiceImpl(target);
          targetService.start();

          monitor.log("Erstelle neu Datenbank");
          targetService.update();

          monitor.log("Migriere Datenbank");
          Class<?> c = Class.forName("de.willuhn.jameica.system.MigrateDB");
          Method method = c.getMethod("migrate", Connection.class,
              Connection.class, ProgressMonitor.class);

          method.invoke(null, sourceService.getConnection(),
              targetService.getConnection(), monitor);
          monitor.log("Migration erfolgreich abgeschlossen");

          Logger.info("Neue Datenbankverbindung in Settings speichern");
          new Settings(JVereinDBService.class).setAttribute("database.driver",
              target.getClass().getName());
          target.saveSettings();

          // TODO welche Meldung?
          // Application.getMessagingFactory()
          // .sendMessage(new StatusBarMessage(
          // "Migration erfolgreich beendet, neue Datenbank gestartet.",
          // StatusBarMessage.TYPE_SUCCESS));
          monitor.setStatusText(
              "Migration erfolgreich beendet, neue Datenbank gestartet.");
          monitor.setStatus(ProgressMonitor.STATUS_DONE);

          // ALte Datenbank beenden, neue starten
          sourceService.stop(true);
          sourceService.setDriver(target);
          sourceService.start();

          monitor.log("Server mit neuer Datenbank neu gestarte");
        }
        catch (ClassNotFoundException | NoSuchMethodException
            | IllegalAccessException e)
        {
          throw new ApplicationException(
              "Die aktuelle Jameica Version unterstützt die Migration nicht");
        }
        catch (InvocationTargetException e)
        {
          Logger.error("Fehler bei der Migration", e.getCause());
          throw new ApplicationException(
              "Fehler bei der Migration: " + e.getCause().getMessage());
        }
        catch (RemoteException e)
        {
          Logger.error("Fehler bei der Migration", e);
          throw new ApplicationException(
              "Fehler bei der Migration: " + e.getMessage());
        }
        finally
        {
          if (targetService != null)
          {
            try
            {
              targetService.stop(true);
            }
            catch (Exception e)
            {
              Logger.error("error while closing new db service", e);
            }
          }
        }
      }

      @Override
      public void interrupt()
      {
      }

      @Override
      public boolean isInterrupted()
      {
        return false;
      }
    });
  }
}
