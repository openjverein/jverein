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

package de.jost_net.JVerein.io;

import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.Map;

import de.jost_net.JVerein.gui.dialogs.AbstractPartExportDialog;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.keys.VorlageTyp;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.util.VorlageUtil;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class AuswertungAltersjubilareCSV
    extends AuswertungAltersjubilareAbstract
{

  private ArrayList<Mitglied> mitglieder = new ArrayList<>();

  private int jahrgang;

  @Override
  public String getName()
  {
    return "Altersjubilare CSV";
  }

  @Override
  public IOFormat[] getIOFormats(Class<?> objectType)
  {
    return getIOFormats(objectType, null);
  }

  @Override
  public IOFormat[] getIOFormats(Class<?> objectType, ExportOptionen optionen)
  {
    if (!Mitglied.class.isAssignableFrom(objectType)
        || optionen == ExportOptionen.IS_NICHTMITGLIEDER
        || optionen == ExportOptionen.IS_SELECTION)
    {
      return null;
    }
    IOFormat f = new IOFormat()
    {

      @Override
      public String getName()
      {
        return AuswertungAltersjubilareCSV.this.getName();
      }

      /**
       * @see de.willuhn.jameica.hbci.io.IOFormat#getFileExtensions()
       */
      @Override
      public String[] getFileExtensions()
      {
        return new String[] { "*.csv" };
      }
    };
    return new IOFormat[] { f };
  }

  @Override
  public String getDateiname(Map<Filter, String> filterMap, Object[] objects,
      ExportOptionen optionen)
  {
    return VorlageUtil.getName(VorlageTyp.AUSWERTUNG_ALTERSJUBILARE_DATEINAME,
        filterMap) + ".csv";
  }

  @Override
  protected void open()
  {
    mitglieder = new ArrayList<>();
  }

  @Override
  protected void startJahrgang(int jahrgang)
  {
    this.jahrgang = jahrgang;
  }

  @Override
  protected void endeJahrgang()
  {
    //
  }

  @Override
  protected void add(Mitglied m) throws RemoteException
  {
    m.addVariable("altersjubilaeum", jahrgang + "");
    mitglieder.add(m);
  }

  @Override
  protected void close() throws ApplicationException
  {
    Logger.debug(String.format("Alterjubiläum-CSV-Export, Jahr=%d", jahr));
    AuswertungMitgliedCSV mcsv = new AuswertungMitgliedCSV();
    mcsv.go(mitglieder, file);
  }

  @Override
  public int getExportDialogOptions()
  {
    return AbstractPartExportDialog.OPTION_NONE;
  }

}
