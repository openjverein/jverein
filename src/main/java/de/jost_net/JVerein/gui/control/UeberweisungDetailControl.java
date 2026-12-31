/**********************************************************************
 * 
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
 **********************************************************************/
package de.jost_net.JVerein.gui.control;

import java.rmi.RemoteException;
import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.gui.formatter.IBANFormatter;
import de.jost_net.JVerein.gui.input.BICInput;
import de.jost_net.JVerein.gui.input.BigDecimalInput;
import de.jost_net.JVerein.gui.input.IBANInput;
import de.jost_net.JVerein.io.Adressbuch.Adressaufbereitung;
import de.jost_net.JVerein.rmi.JVereinDBObject;
import de.jost_net.JVerein.rmi.Ueberweisung;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.input.Input;
import de.willuhn.jameica.gui.input.TextInput;
import de.willuhn.util.ApplicationException;

public class UeberweisungDetailControl extends VorZurueckControl
    implements Savable
{

  private TextInput mitglied;

  private BigDecimalInput betrag;

  private Input vzweck;

  private BICInput bic;

  private IBANInput iban;

  private Ueberweisung ueberweisung;

  public UeberweisungDetailControl(AbstractView view)
  {
    super(view);
  }

  private Ueberweisung getUeberweisung()
  {
    if (ueberweisung != null)
    {
      return ueberweisung;
    }
    ueberweisung = (Ueberweisung) getCurrentObject();
    return ueberweisung;
  }

  public TextInput getMitglied() throws RemoteException
  {
    if (mitglied != null)
    {
      return mitglied;
    }
    String text = "";
    if (getUeberweisung().getMitglied() != null)
    {
      text = Adressaufbereitung.getNameVorname(getUeberweisung().getMitglied());
    }
    mitglied = new TextInput(text);
    mitglied.setName("Mitglied");
    mitglied.setEnabled(false);
    return mitglied;
  }

  public Input getVZweck() throws RemoteException
  {
    if (vzweck != null)
    {
      return vzweck;
    }
    vzweck = new TextInput(getUeberweisung().getVerwendungszweck(), 140);
    vzweck.setName("Verwendungszweck");
    vzweck.setEnabled(false);
    return vzweck;
  }

  public BICInput getBIC() throws RemoteException
  {
    if (bic != null)
    {
      return bic;
    }
    bic = new BICInput(getUeberweisung().getBic());
    bic.setName("BIC");
    bic.setEnabled(false);
    return bic;
  }

  public IBANInput getIBAN() throws RemoteException
  {
    if (iban != null)
    {
      return iban;
    }
    iban = new IBANInput(
        new IBANFormatter().format(getUeberweisung().getIban()), getBIC());
    iban.setName("IBAN");
    iban.setEnabled(false);
    return iban;
  }

  public BigDecimalInput getBetrag() throws RemoteException
  {
    if (betrag != null)
    {
      return betrag;
    }
    betrag = new BigDecimalInput(getUeberweisung().getBetrag(),
        Einstellungen.BIGDECIMALFORMAT);
    betrag.setName("Betrag");
    betrag.setEnabled(false);
    return betrag;
  }

  @Override
  public JVereinDBObject prepareStore()
      throws RemoteException, ApplicationException
  {
    return null;
  }

  @Override
  public void handleStore() throws ApplicationException
  {
    // Überweisung ist nicht änderbar
  }

}
