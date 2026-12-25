package de.jost_net.JVerein.gui.parts;

import java.rmi.RemoteException;

import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.TabFolder;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.gui.control.AbrechnungslaufDetailControl;
import de.jost_net.JVerein.keys.Abrechnungsmodi;
import de.willuhn.jameica.gui.Part;
import de.willuhn.jameica.gui.util.ColumnLayout;
import de.willuhn.jameica.gui.util.LabelGroup;
import de.willuhn.jameica.gui.util.SimpleContainer;
import de.willuhn.jameica.gui.util.TabGroup;
import de.willuhn.logging.Logger;

public class AbrechnungslaufPart implements Part
{
  // Statische Variable, die den zuletzt ausgewählten Tab speichert.
  private static int tabindex = -1;

  private AbrechnungslaufDetailControl control;

  private String lastschriftenTitel = "Lastschriften";

  public AbrechnungslaufPart(AbrechnungslaufDetailControl control)
  {
    this.control = control;
    try
    {
      if (control.getAbrechnungslauf().getModus() == Abrechnungsmodi.GUTSCHRIFT)
      {
        lastschriftenTitel = "Überweisungen";
      }
    }
    catch (RemoteException e)
    {
      Logger.error("Fehler", e);
    }
  }

  @Override
  public void paint(Composite parent) throws RemoteException
  {
    LabelGroup group = new LabelGroup(parent, "Detaildaten");

    ColumnLayout cl = new ColumnLayout(group.getComposite(), 2);
    SimpleContainer left = new SimpleContainer(cl.getComposite());
    SimpleContainer rigth = new SimpleContainer(cl.getComposite());
    left.addInput(control.getDatum());
    left.addInput(control.getAbgeschlossen());
    left.addInput(control.getAbrechnungsmodus());
    left.addInput(control.getFaelligkeit());
    left.addInput(control.getAbrechnungStichtag());
    rigth.addInput(control.getEintrittsdatum());
    rigth.addInput(control.getAustrittsdatum());
    rigth.addInput(control.getZahlungsgrund());
    rigth.addInput(control.getZusatzAbrechnungen());
    rigth.addInput(control.getBemerkung());

    TabFolder folder = new TabFolder(parent, SWT.BORDER);
    folder.setLayoutData(new GridData(GridData.FILL_BOTH));

    TabGroup tabBuchung = new TabGroup(folder, "Buchungen", true, 1);
    control.getBuchungList().paint(tabBuchung.getComposite());

    TabGroup tabSollbuchung = new TabGroup(folder, "Sollbuchungen", true, 1);
    control.getSollbuchungList().paint(tabSollbuchung.getComposite());

    TabGroup tabLastschriften = new TabGroup(folder, lastschriftenTitel, true,
        1);
    control.getLastschriftList().paint(tabLastschriften.getComposite());

    if ((boolean) Einstellungen.getEinstellung(Property.ZUSATZBETRAG))
    {
      TabGroup tabZusatzbetraege = new TabGroup(folder, "Zusatzbeträge", true,
          1);
      control.getZusatzbetraegeList().paint(tabZusatzbetraege.getComposite());
    }

    TabGroup tabAlleBuchung = new TabGroup(folder, "Zugeordnete Buchungen",
        true, 1);
    control.getAlleBuchungList().paint(tabAlleBuchung.getComposite());

    // Aktiver zuletzt ausgewählter Tab.
    if (tabindex != -1)
    {
      folder.setSelection(tabindex);
      control.setFolderSelection(tabindex);
    }
    folder.addSelectionListener(new SelectionListener()
    {
      @Override
      public void widgetSelected(SelectionEvent evt)
      {
        tabindex = folder.getSelectionIndex();
        control.setFolderSelection(tabindex);
      }

      @Override
      public void widgetDefaultSelected(SelectionEvent e)
      {
      }
    });
  }

}
