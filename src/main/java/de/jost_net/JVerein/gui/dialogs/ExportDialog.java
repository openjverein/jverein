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
package de.jost_net.JVerein.gui.dialogs;

import java.io.File;
import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.DirectoryDialog;
import org.eclipse.swt.widgets.FileDialog;

import de.jost_net.JVerein.Queries.MitgliedQuery.MitgliedAuswahl;
import de.jost_net.JVerein.Variable.FilterMap;
import de.jost_net.JVerein.gui.control.BuchungsControl;
import de.jost_net.JVerein.gui.control.FilterControl;
import de.jost_net.JVerein.gui.control.MitgliedControl;
import de.jost_net.JVerein.gui.dialogs.AbstractPartExportDialog.ExportArt;
import de.jost_net.JVerein.gui.parts.HelpButton;
import de.jost_net.JVerein.io.ExportLayoutParam;
import de.jost_net.JVerein.io.Exporter;
import de.jost_net.JVerein.io.Exporter.ExportOptionen;
import de.jost_net.JVerein.io.FileViewer;
import de.jost_net.JVerein.io.IOFormat;
import de.jost_net.JVerein.io.IORegistry;
import de.jost_net.JVerein.keys.Filter;
import de.willuhn.datasource.GenericObject;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.dialogs.AbstractDialog;
import de.willuhn.jameica.gui.input.CheckboxInput;
import de.willuhn.jameica.gui.input.Input;
import de.willuhn.jameica.gui.input.LabelInput;
import de.willuhn.jameica.gui.input.SelectInput;
import de.willuhn.jameica.gui.parts.Button;
import de.willuhn.jameica.gui.parts.ButtonArea;
import de.willuhn.jameica.gui.util.Container;
import de.willuhn.jameica.gui.util.SimpleContainer;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.BackgroundTask;
import de.willuhn.jameica.system.OperationCanceledException;
import de.willuhn.jameica.system.Settings;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.ProgressMonitor;

/**
 * Dialog, ueber den Daten exportiert werden koennen.
 */
public class ExportDialog extends AbstractDialog<Object>
{

  private final static int WINDOW_WIDTH = 420;

  private Input exporterListe = null;

  private CheckboxInput openFile = null;

  private Object[] objects = null;

  private Class<?> type = null;

  private Settings settings = null;

  private String helplink = null;

  private FilterControl control = null;

  public ExportDialog(Object[] objects, String helplink, FilterControl control)
  {
    super(POSITION_CENTER);
    setTitle("Daten-Export");
    this.setSize(WINDOW_WIDTH, SWT.DEFAULT);

    this.objects = objects;
    this.control = control;
    this.helplink = helplink;

    if (objects != null && objects.length > 0)
    {
      this.type = objects[0].getClass();
    }

    settings = new Settings(this.getClass());
    settings.setStoreWhenRead(true);
  }

  /**
   * @see de.willuhn.jameica.gui.dialogs.AbstractDialog#paint(org.eclipse.swt.widgets.Composite)
   */
  @Override
  protected void paint(Composite parent) throws Exception
  {
    Container group = new SimpleContainer(parent);
    group.addText(
        "Bitte wählen Sie das gewünschte Dateiformat aus für den Export aus",
        true);

    Input formats = getExporterList();
    group.addLabelPair("Verfügbare Formate:", formats);

    boolean exportEnabled = !(formats instanceof LabelInput);

    if (exportEnabled)
    {
      group.addCheckbox(getOpenFile(), "Datei nach dem Export öffnen");
    }
    ButtonArea buttons = new ButtonArea();
    buttons.addButton(new HelpButton(helplink));
    Button button = new Button("Export starten", c -> export(), null, true,
        "ok.png");
    button.setEnabled(exportEnabled);
    buttons.addButton(button);
    buttons.addButton("Abbrechen", c -> close(), null, false,
        "process-stop.png");
    group.addButtonArea(buttons);

    getShell()
        .setMinimumSize(getShell().computeSize(WINDOW_WIDTH, SWT.DEFAULT));
  }

  /**
   * Exportiert die Daten.
   * 
   * @throws ApplicationException
   */
  private void export() throws ApplicationException
  {
    Exp exp = null;

    try
    {
      exp = (Exp) getExporterList().getValue();
    }
    catch (Exception e)
    {
      Logger.error("error while saving export file", e);
      throw new ApplicationException("Fehler beim Starten des Exports", e);
    }

    if (exp == null || exp.exporter == null)
    {
      throw new ApplicationException("Bitte wählen Sie ein Export-Format aus");
    }
    settings.setAttribute("lastformat", exp.format.getName());
    final boolean open = ((Boolean) getOpenFile().getValue()).booleanValue();
    settings.setAttribute("open", open);

    String[] fileExtensions = exp.format.getFileExtensions();
    boolean pdfFormat = hasFileExtension(fileExtensions, "pdf");
    String prefix = exp.exporter.getName().replaceAll(" ", "-") + ".";
    final Exporter exporter = exp.exporter;

    close();

    try
    {
      // Filter für Filterparameter-Ausgabe
      Map<Filter, String> filterAusgabeMap = null;

      // Filter für Vorlagen
      Map<Filter, String> filterMap = null;

      // Wenn FilterControl gesetzt ist, dann Map übernehmen
      if (control != null)
      {
        filterAusgabeMap = control.getFilterText(false);
        filterMap = control.getFilterText(true);
      }

      // Die Ausgabe hat eigene Parameter und nutzt nicht die gefilterte
      // Mitgliederliste. Es wird ein eigener AusgabeControl erzeugt mit den
      // Ausgabeparametern als Filterliste
      if (exporter.getAusgabeParameter() != null)
      {
        AuswertungExportDialog d = new AuswertungExportDialog(
            AuswertungExportDialog.POSITION_CENTER,
            exporter.getAusgabeParameter());

        Map<Filter, String> ausgabeMap = d.open();
        if (ausgabeMap == null)
        {
          throw new OperationCanceledException();
        }

        if (control == null)
        {
          filterMap = ausgabeMap;
          filterAusgabeMap = ausgabeMap;
        }
        else
        {
          // Die Ausgabe Map wird zu FilterMap hinzugefügt
          filterMap.putAll(ausgabeMap);
          filterAusgabeMap.putAll(ausgabeMap);
        }
      }

      ExportLayoutParam params;

      ExportOptionen bereich = getOptionen();

      if (pdfFormat)
      {
        int exportDialogOptions = exporter.getExportDialogOptions();
        // Wenn kein filterMap angegeben ist, können auch die Filter nicht
        // ausgegeben werden
        if (filterMap == null)
        {
          exportDialogOptions = exportDialogOptions
              & ~AbstractPartExportDialog.OPTION_FILTER_PARAMS;

          // Leere FilterMap, damit im Dateinamen nicht der Filtername steht.
          filterMap = new HashMap<>();
          for (Filter filter : Filter.values())
          {
            filterMap.put(filter, "");
          }
        }
        // Layout Parameter abfragen
        ExporterExportDialog d = new ExporterExportDialog(
            exporter.hasColortable2(), prefix, ExportArt.PDF,
            exporter.getTitle(filterMap, objects, bereich),
            exporter.getSubtitle(filterMap, objects, bereich),
            exporter.getDateiname(filterMap, objects, bereich),
            exportDialogOptions);
        if (!d.open())
        {
          throw new OperationCanceledException();
        }
        params = d.getParams();
      }
      else
      {
        params = new ExportLayoutParam();
        params.setTitle(exporter.getTitle(filterMap, objects, bereich));
        params.setSubtitle(exporter.getSubtitle(filterMap, objects, bereich));
      }

      final String filename;
      if (exporter.isDirectoryExport())
      {
        DirectoryDialog fd = new DirectoryDialog(GUI.getShell(), SWT.NONE);

        fd.setText("Exportverzeichnis auswählen");
        fd.setMessage("Bitte wählen Sie das Zielverzeichnis aus.");
        String path = settings.getString("lastdir",
            System.getProperty("user.home"));
        if (path != null && path.length() > 0)
        {
          fd.setFilterPath(path);
        }
        filename = fd.open();
      }
      else
      {
        FileDialog fd = new FileDialog(GUI.getShell(), SWT.SAVE);
        fd.setText(
            "Bitte geben Sie eine Datei ein, in die die Daten exportiert werden sollen.");
        fd.setOverwrite(true);
        fd.setFileName(exporter.getDateiname(filterMap, objects, bereich));
        if (fileExtensions != null && fileExtensions.length > 0)
        {
          fd.setFilterExtensions(fileExtensions);
        }
        String path = settings.getString("lastdir",
            System.getProperty("user.home"));
        if (path != null && path.length() > 0)
        {
          fd.setFilterPath(path);
        }
        filename = fd.open();

      }
      if (filename == null || filename.length() == 0)
      {
        throw new OperationCanceledException("Abgebrochen");
      }
      final File file = new File(filename);

      // Wir merken uns noch das Verzeichnis vom letzten mal
      settings.setAttribute("lastdir",
          exporter.isDirectoryExport() ? file.getPath() : file.getParent());

      Map<Filter, String> filter = filterAusgabeMap;
      BackgroundTask t = new BackgroundTask()
      {
        @Override
        public void run(ProgressMonitor monitor) throws ApplicationException
        {
          try
          {
            exporter.doExport(objects, filter, file, params, monitor);

            monitor.setPercentComplete(100);
            monitor.setStatus(ProgressMonitor.STATUS_DONE);
            String ausgabePfad = null;
            if (file.isDirectory())
            {
              ausgabePfad = file.getPath();
            }
            else
            {
              ausgabePfad = file.getParent();
            }
            GUI.getStatusBar().setSuccessText(
                String.format("Daten exportiert nach %s", ausgabePfad));
            monitor.setStatusText(
                String.format("Daten exportiert nach %s", ausgabePfad));

            if (open)
            {
              FileViewer.show(file);
            }
          }
          catch (ApplicationException ae)
          {
            GUI.getStatusBar().setErrorText(ae.getMessage());
            throw ae;
          }
          catch (OperationCanceledException oce)
          {
            throw oce;
          }
          catch (Exception e)
          {
            String s = file.getParent();
            Logger.error("error while writing objects to " + s, e);
            ApplicationException ae = new ApplicationException(
                String.format("Fehler beim Exportieren der Daten in %s", s), e);
            GUI.getStatusBar().setErrorText(ae.getMessage());
            throw ae;
          }
        }

        @Override
        public void interrupt()
        {
          //
        }

        @Override
        public boolean isInterrupted()
        {
          return false;
        }
      };
      Application.getController().start(t);

    }
    catch (OperationCanceledException | ApplicationException e)
    {
      throw e;
    }
    catch (Exception e)
    {
      String text = "Fehler beim Erstellen des Reports.";
      Logger.error(text, e);
      throw new ApplicationException(text);
    }
  }

  private ExportOptionen getOptionen()
  {
    if (control instanceof BuchungsControl buchungsControl
        && !buchungsControl.getGeldkonto())
    {
      return ExportOptionen.IS_ANLAGENKONTO;
    }

    if (control instanceof MitgliedControl mitgliedControl
        && mitgliedControl.getMitgliedAuswahl() != MitgliedAuswahl.MITGLIEDER)
    {
      return ExportOptionen.IS_NICHTMITGLIEDER;
    }

    if (control == null)
    {
      return ExportOptionen.IS_SELECTION;
    }
    return null;
  }

  private static boolean hasFileExtension(String[] fileExtensions,
      String expectedExtension)
  {
    if (fileExtensions == null)
    {
      return false;
    }
    for (String fileExtension : fileExtensions)
    {
      String normalized = fileExtension.replaceFirst("^\\*?\\.", "");
      if (normalized.equalsIgnoreCase(expectedExtension))
      {
        return true;
      }
    }
    return false;
  }

  /**
   * Liefert eine Checkbox.
   * 
   * @return Checkbox.
   */
  private CheckboxInput getOpenFile()
  {
    if (this.openFile == null)
    {
      this.openFile = new CheckboxInput(settings.getBoolean("open", true));
    }
    return this.openFile;
  }

  /**
   * Liefert eine Liste der verfuegbaren Exporter.
   * 
   * @return Liste der Exporter.
   * @throws Exception
   */
  private Input getExporterList() throws Exception
  {
    if (exporterListe != null)
    {
      return exporterListe;
    }

    Exporter[] exporters = IORegistry.getExporters();

    int size = 0;
    ArrayList<Exp> l = new ArrayList<>();
    String lastFormat = settings.getString("lastformat", null);
    Exp selected = null;

    ExportOptionen optionen = getOptionen();
    for (int i = 0; i < exporters.length; ++i)
    {
      Exporter exp = exporters[i];
      if (exp == null)
      {
        continue;
      }
      IOFormat[] formats = exp.getIOFormats(type, optionen);
      if (formats == null || formats.length == 0)
      {
        Logger.debug("exporter " + exp.getName()
            + " provides no export formats for " + type + " skipping");
        continue;
      }
      for (IOFormat format : formats)
      {
        size++;
        Exp e = new Exp(exp, format);
        l.add(e);

        String lf = e.format.getName();
        if (lastFormat != null && lf != null && lf.equals(lastFormat))
        {
          selected = e;
        }
      }
    }

    if (size == 0)
    {
      exporterListe = new LabelInput("Keine Export-Filter verfügbar");
      return exporterListe;
    }

    Collections.sort(l);
    exporterListe = new SelectInput(l, selected);
    return exporterListe;
  }

  /**
   * @see de.willuhn.jameica.gui.dialogs.AbstractDialog#getData()
   */
  @Override
  protected Object getData() throws Exception
  {
    return null;
  }

  /**
   * Hilfsklasse zur Anzeige der Exporter.
   */
  private class Exp implements GenericObject, Comparable<Object>
  {

    private Exporter exporter = null;

    private IOFormat format = null;

    private Exp(Exporter exporter, IOFormat format)
    {
      this.exporter = exporter;
      this.format = format;
    }

    /**
     * @see de.willuhn.datasource.GenericObject#getAttribute(java.lang.String)
     */
    @Override
    public Object getAttribute(String arg0)
    {
      return this.format.getName();
    }

    /**
     * @see de.willuhn.datasource.GenericObject#getAttributeNames()
     */
    @Override
    public String[] getAttributeNames()
    {
      return new String[] { "name" };
    }

    /**
     * @see de.willuhn.datasource.GenericObject#getID()
     */
    @Override
    public String getID()

    {
      return this.exporter.getClass().getName() + "#" + this.format.getName();
    }

    /**
     * @see de.willuhn.datasource.GenericObject#getPrimaryAttribute()
     */
    @Override
    public String getPrimaryAttribute()
    {
      return "name";
    }

    /**
     * @see de.willuhn.datasource.GenericObject#equals(de.willuhn.datasource.GenericObject)
     */
    @Override
    public boolean equals(GenericObject arg0) throws RemoteException
    {
      if (arg0 == null)
      {
        return false;
      }
      return this.getID().equals(arg0.getID());
    }

    /**
     * @see java.lang.Comparable#compareTo(java.lang.Object)
     */
    @Override
    public int compareTo(Object o)
    {
      if (o == null || !(o instanceof Exp))
      {
        return -1;
      }
      try
      {
        return this.format.getName().compareTo(((Exp) o).format.getName());
      }
      catch (Exception e)
      {
        // Tss, dann halt nicht
      }
      return 0;
    }
  }
}
