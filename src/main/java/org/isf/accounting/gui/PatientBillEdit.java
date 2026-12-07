/*
 * Open Hospital (www.open-hospital.org)
 * Copyright © 2006-2026 Informatici Senza Frontiere (info@informaticisenzafrontiere.org)
 *
 * Open Hospital is a free and open source software for healthcare data management.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * https://www.gnu.org/licenses/gpl-3.0-standalone.html
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package org.isf.accounting.gui;

import static org.isf.utils.Constants.DATE_TIME_FORMATTER;

import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import javax.swing.event.EventListenerList;
import javax.swing.event.TableModelListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableModel;

import org.isf.accounting.gui.BillItemGroupBrowser.BillItemGroupListener;
import org.isf.accounting.manager.BillBrowserManager;
import org.isf.accounting.model.Bill;
import org.isf.accounting.model.BillItemGroupItem;
import org.isf.accounting.model.BillItems;
import org.isf.accounting.model.BillPayments;
import org.isf.admission.manager.AdmissionBrowserManager;
import org.isf.admission.model.Admission;
import org.isf.generaldata.GeneralData;
import org.isf.generaldata.MessageBundle;
import org.isf.generaldata.TxtPrinter;
import org.isf.hospital.manager.HospitalBrowsingManager;
import org.isf.medicals.manager.MedicalBrowsingManager;
import org.isf.medicals.model.Medical;
import org.isf.medicalstockward.manager.MovWardBrowserManager;
import org.isf.medicalstockward.model.MedicalWard;
import org.isf.menu.gui.MainMenu;
import org.isf.menu.manager.Context;
import org.isf.menu.manager.UserBrowsingManager;
import org.isf.menu.model.User;
import org.isf.partner.manager.PartnerBrowserManager;
import org.isf.partner.model.Partner;
import org.isf.patient.gui.SelectPatient;
import org.isf.patient.gui.SelectPatient.SelectionListener;
import org.isf.patient.manager.PatientBrowserManager;
import org.isf.patient.model.Patient;
import org.isf.priceslist.manager.PriceListManager;
import org.isf.priceslist.model.Price;
import org.isf.priceslist.model.PriceList;
import org.isf.pricesothers.manager.PricesOthersManager;
import org.isf.pricesothers.model.PricesOthers;
import org.isf.reductionplan.manager.PatientReductionPlanManager;
import org.isf.reductionplan.manager.ReductionPlanManager;
import org.isf.reductionplan.model.AppliedReduction;
import org.isf.reductionplan.model.ReductionPlan;
import org.isf.stat.gui.report.GenericReportBill;
import org.isf.utils.exception.OHException;
import org.isf.utils.exception.OHServiceException;
import org.isf.utils.exception.gui.OHServiceExceptionUtil;
import org.isf.utils.jobjects.GoodDateTimeSpinnerChooser;
import org.isf.utils.jobjects.GoodDateTimeToggleChooser;
import org.isf.utils.jobjects.MessageDialog;
import org.isf.utils.jobjects.OhTableModel;
import org.isf.utils.time.RememberDates;
import org.isf.utils.time.TimeTools;
import org.isf.ward.manager.WardBrowserManager;
import org.isf.ward.model.Ward;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.github.lgooddatepicker.components.TimePicker;
import com.github.lgooddatepicker.zinternaltools.DateChangeEvent;
import com.github.lgooddatepicker.zinternaltools.TimeChangeEvent;

/**
 * Create a single Patient Bill which affects tables BILLS, BILLITEMS and BILLPAYMENTS
 *
 * @author Mwithi
 */
public class PatientBillEdit extends JDialog implements SelectionListener, BillItemGroupListener {

	private static final Logger LOGGER = LoggerFactory.getLogger(PatientBillEdit.class);
	private static final ImageIcon ADMISSION_ICON = new ImageIcon("rsc/icons/bed_icon.png");
	private static final String OPD_TEXT = MessageBundle.getMessage("angal.common.opd.txt");

	// LISTENER INTERFACE --------------------------------------------------------
	private EventListenerList patientBillListener = new EventListenerList();

	public interface PatientBillListener extends EventListener {

		void billInserted(AWTEvent aEvent);
	}

	public void addPatientBillListener(PatientBillListener l) {
		patientBillListener.add(PatientBillListener.class, l);
	}

	private void fireBillInserted(Bill aBill) {
		AWTEvent event = new AWTEvent(aBill, AWTEvent.RESERVED_ID_MAX + 1) {

			private static final long serialVersionUID = 1L;
		};

		EventListener[] listeners = patientBillListener.getListeners(PatientBillListener.class);
		for (EventListener listener : listeners) {
			((PatientBillListener) listener).billInserted(event);
		}
	}

	@Override
	public void patientSelected(Patient patient) {
		List<Bill> patientPendingBills = new ArrayList<>();
		Admission patientAdmission = admissionBrowserManager.getCurrentAdmission(patient);

		try {
			patientPendingBills = billBrowserManager.getPendingBills(patient.getCode());
		} catch (OHServiceException ohServiceException) {
			LOGGER.error(ohServiceException.getMessage(), ohServiceException);
		}

		if (patientPendingBills.isEmpty()) {
			// BILL
			thisBill.setBillPatient(patient);
			thisBill.setIsPatient(true);
			thisBill.setPatName(patient.getName());
			thisBill.setAdmission(patientAdmission);
			setPatientSelected(patient);
			modified = true;
		} else {
			if (patientPendingBills.size() == 1) {
				if (GeneralData.ALLOWMULTIPLEOPENEDBILL) {
					int response = MessageDialog.yesNo(this, "angal.newbill.thispatienthasapendingbilldoyouwanttocreateanother.msg");
					if (response == JOptionPane.YES_OPTION) {
						insert = true;
						thisBill.setBillPatient(patient);
						thisBill.setIsPatient(true);
						thisBill.setPatName(patient.getName());
						thisBill.setAdmission(patientAdmission);
						setPatientSelected(patient);
						modified = true;
					} else if (response == JOptionPane.NO_OPTION) {
						setPatientSelected(patient);
						initData(patientPendingBills.get(0), false);
					} else {
						return;
					}
				} else {
					MessageDialog.error(null, "angal.newbill.thispatienthasapendingbill.msg");
					setPatientSelected(patient);
					initData(patientPendingBills.get(0), false);
				}
			} else {
				if (GeneralData.ALLOWMULTIPLEOPENEDBILL) {
					int response = MessageDialog.yesNo(this, "angal.newbill.thispatienthasmorethanonependingbilldoyouwanttocreateanother.msg");
					if (response == JOptionPane.YES_OPTION) {
						insert = true;
						thisBill.setBillPatient(patient);
						thisBill.setIsPatient(true);
						thisBill.setPatName(patient.getName());
						thisBill.setAdmission(patientAdmission);
						setPatientSelected(patient);
						modified = true;
					} else if (response == JOptionPane.NO_OPTION) {
						Bill selectedBill = selectPendingBill(patientPendingBills);
						if (selectedBill != null) {
							setPatientSelected(patient);
							initData(selectedBill, false);
							/* ****** Check if it is same month ************** */
							// checkIfSameMonth();
							/* *********************************************** */
						}
					} else {
						return;
					}
				} else {
					Bill selectedBill = selectPendingBill(patientPendingBills);
					if (selectedBill != null) {
						setPatientSelected(patient);
						initData(selectedBill, false);
					}
				}
			}
		}
		updateGUI();
		checkBill();
	}

	private Bill selectPendingBill(List<Bill> pendingBills) {
		String[] columnNames = {
				MessageBundle.getMessage("angal.common.date.txt"),
				MessageBundle.getMessage("angal.common.id.txt"),
				MessageBundle.getMessage("angal.common.amount.txt"),
				MessageBundle.getMessage("angal.billbrowser.balance.col"),
				MessageBundle.getMessage("angal.billbrowser.user.txt")
		};
		Object[][] billRows = pendingBills.stream()
				.map(bill -> new Object[] {
						bill.getDate().format(DATE_TIME_FORMATTER),
						bill.getId(),
						bill.getAmount(),
						bill.getBalance(),
						bill.getUser()
				})
				.toArray(Object[][]::new);
		JTable billTable = new JTable(new DefaultTableModel(billRows, columnNames) {
			private static final long serialVersionUID = 1L;

			@Override
			public boolean isCellEditable(int row, int column) {
				return false;
			}
		});
		billTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		billTable.setRowSelectionInterval(0, 0);
		int[] preferredWidths = { 140, 70, 110, 110, 160 };
		for (int column = 0; column < preferredWidths.length; column++) {
			billTable.getColumnModel().getColumn(column).setPreferredWidth(preferredWidths[column]);
		}

		JScrollPane billScrollPane = new JScrollPane(billTable);
		billScrollPane.setPreferredSize(new Dimension(750, 300));
		JPanel selectionPanel = new JPanel(new BorderLayout(0, 5));
		selectionPanel.add(new JLabel(MessageBundle.getMessage("angal.billbrowser.pleaseselectabill.msg")), BorderLayout.NORTH);
		selectionPanel.add(billScrollPane, BorderLayout.CENTER);
		int response = JOptionPane.showConfirmDialog(
				this,
				selectionPanel,
				MessageBundle.getMessage("angal.billbrowser.bills.title"),
				JOptionPane.OK_CANCEL_OPTION,
				JOptionPane.QUESTION_MESSAGE);
		if (response != JOptionPane.OK_OPTION || billTable.getSelectedRow() < 0) {
			return null;
		}
		return pendingBills.get(billTable.convertRowIndexToModel(billTable.getSelectedRow()));
	}

    @Override
    public void groupSelected(List<BillItemGroupItem> items) {

        if (items == null || items.isEmpty()) {
            return;
        }

        if (selectedPatient == null) {

            JOptionPane.showMessageDialog(
                    PatientBillEdit.this,
                    MessageBundle.getMessage("angal.newbill.pleaseselectapatient")
            );

            return;
        }

        boolean stockMovementEnabled = GeneralData.STOCKMVTONBILLSAVE;

        Ward selectedWard = null;
        String wardCode = "";

        Object selected = wardComboBox.getSelectedItem();

        if (selected instanceof Ward) {
            selectedWard = (Ward) selected;
            wardCode = selectedWard.getCode();
        }

        if ((wardCode == null || wardCode.isEmpty()) && stockMovementEnabled) {

            JOptionPane.showMessageDialog(
                    PatientBillEdit.this,
                    MessageBundle.getMessage("angal.newbill.pleaseselectaward")
            );

            return;
        }

        List<String> errors = new ArrayList<>();
        List<BillItems> validBillItems = new ArrayList<>();

        for (BillItemGroupItem groupItem : items) {

            try {

                Price price = getPrice(groupItem.getPriceId());

                if (price == null) {

                    errors.add(
                            MessageBundle.getMessage("angal.newbill.pricenotfoundforitem")
                                    + " : "
                                    + groupItem.getDescription()
                    );

                    continue;
                }

                if ("MED".equals(price.getGroup())) {

                    MedicalWard medicalWard = getMedicalWard(price);
                    if (medicalWard == null) {

                        errors.add(groupItem.getDescription()
                                + " - "
                                        + MessageBundle.getMessage("angal.newbill.stocknotavailableforitem")
                        );

                        continue;
                    }
                }

                BillItems billItem = buildBillItem(
                        price,
                        groupItem.getQuantity(),
                        groupItem.getDescription()
                );

                if (billItem == null) {
                    continue;
                }

                billItem.setItemAmount(getVariablePriceAmount(price, billItem.getItemAmount()));

                if ("MED".equals(price.getGroup())) {

                    MedicalWard medicalWard = getMedicalWard(price);

                    if (medicalWard != null
                            && medicalWard.getMedical() != null) {

                        billItem.setItemDisplayCode(
                                medicalWard.getMedical().getProdCode()
                        );
                    }

                } else if ("OTH".equals(price.getGroup())) {

                    try {

                        othPrices = pricesOthersManager.getOthers();

                        PricesOthers pricesOther = null;

                        if (othPrices != null) {

                            pricesOther = othPrices.stream()
                                    .filter(p ->
                                            p.getId() == Integer.parseInt(price.getItem()))
                                    .findFirst()
                                    .orElse(null);
                        }

                        if (pricesOther != null) {
                            billItem.setItemDisplayCode(pricesOther.getCode());
                        }

                    } catch (OHServiceException e) {

                        LOGGER.error("Error loading other prices", e);
                    }
                }

                validBillItems.add(billItem);

            } catch (Exception e) {

                errors.add(
                        groupItem.getDescription()
                                + " - "
                                + e.getMessage()
                );
            }
        }

        if (!errors.isEmpty() && validBillItems.isEmpty()) {

            JOptionPane.showMessageDialog(
                    PatientBillEdit.this,
                    MessageBundle.getMessage("angal.newbill.allitemscontainerrors")
                            + "\n"
                            + String.join("\n", errors),
                    MessageBundle.getMessage("angal.common.errordialogtitle"),
                    JOptionPane.ERROR_MESSAGE
            );

            return;
        }

        if (!errors.isEmpty()) {

            int action = JOptionPane.showConfirmDialog(
                    PatientBillEdit.this,
                    MessageBundle.getMessage("angal.newbill.someitemscontainerrors")
                            + "\n\n"
                            + String.join("\n", errors)
                            + "\n\n"
                            + MessageBundle.getMessage("angal.newbill.addvaliditemsonly"),
                    MessageBundle.getMessage("angal.common.confirmactiondialogtitle"),
                    JOptionPane.YES_NO_OPTION
            );

            /*
             * NO = CANCEL EVERYTHING
             */
            if (action != JOptionPane.YES_OPTION) {
                return;
            }
        }

        billItems.addAll(validBillItems);

        modified = true;

        updateTotals();
        updateGUI();

        if (!validBillItems.isEmpty()) {

            selectedBillItem = validBillItems.get(validBillItems.size() - 1);

            loadFields();

            quantityTextField.setText(
                    String.valueOf(selectedBillItem.getItemQuantity())
            );
        }

        jTableBill.updateUI();
    }

	private static final long serialVersionUID = 1L;
	private JTable jTableBill;
	private JScrollPane jScrollPaneBill;
	private JButton jButtonAddMedical;
	private JButton jButtonAddOperation;
	private JButton jButtonAddExam;
	private JButton jButtonAddOther;
	private JButton jButtonAddPayment;
	private JButton jButtonHistory;
	private JPanel jPanelButtons;
	private JPanel jPanelDate;
	private JPanel jPanelPatient;
	private JTable jTablePayment;
	private JScrollPane jScrollPanePayment;
	private JTextField jTextFieldPatient;
	private JComboBox<PriceList> jComboBoxPriceList;
	private JPanel jPanelData;
	private JPanel jPanelPrice;
	private JTable jTableTotal;
	private JScrollPane jScrollPaneTotal;
	private JTable jTableBigTotal;
	private JScrollPane jScrollPaneBigTotal;
	private JTable jTableBalance;
	private JScrollPane jScrollPaneBalance;
	private JPanel jPanelTop;
	private GoodDateTimeToggleChooser jCalendarDate;
	private JLabel jLabelDate;
	private JLabel jLabelUser;
	private JLabel jLabelPatient;
	private JButton jButtonRemoveItem;
	private JLabel jLabelPriceList;
	private JLabel jLabelWard;
	private JButton jButtonRemovePayment;
	private JButton jButtonAddRefund;
	private JPanel jPanelButtonsPayment;
	private JPanel jPanelButtonsBill;
	private JPanel jPanelButtonsActions;
	private JButton jButtonClose;
	private JButton jButtonPaid;
    private JButton jButtonPrintBill;
	private JButton jButtonSave;
	private JButton jButtonBalance;
	private JButton jButtonCustom;
	private JButton jButtonPickPatient;
	private JButton jButtonTrashPatient;
	private JComboBox<User> jComboBoxGuarantor;
	private JLabel jLabelGuarantor;
	private JButton jButtonAddPrescription;
	private JPanel searchDisplayPanel;

	private static final int PANEL_WIDTH = 450;
	private static final int BUTTON_WIDTH = 190;
	private static final int BUTTON_WIDTH_BILL = 190;
	private static final int BUTTON_WIDTH_PAYMENT = 190;
	private static final int PRICE_WIDTH = 190;
	private static final int CURRENCY_CODE_WIDTH = 40;
	private static final int QUANTITY_WIDTH = 40;
	private static final int BILL_HEIGHT = 280;
	private static final int TOTAL_HEIGHT = 20;
	private static final int BIG_TOTAL_HEIGHT = 20;
	private static final int PAYMENT_HEIGHT = 150;
	private static final int BALANCE_HEIGHT = 20;
	private static final int BUTTON_HEIGHT = 25;
	private static final Dimension PATIENT_DIMENSION = new Dimension(200, 20);
	private static final Dimension LABELS_DIMENSION = new Dimension(60, 20);
	private static final Dimension USER_DIMENSION = new Dimension(220, 20);
	private static final Dimension WARD_DIMENSION = new Dimension(195, 20);
	private static final Dimension TOTAL_TABLE_SIZE = new Dimension(PANEL_WIDTH, TOTAL_HEIGHT);
	private static final Dimension BIGTOTAL_TABLE_SIZE = new Dimension(PANEL_WIDTH, BIG_TOTAL_HEIGHT);
	private static final Dimension BALANCE_TABLE_SIZE = new Dimension(PANEL_WIDTH, BALANCE_HEIGHT);
	private static final Dimension BUTTON_ITEM_SIZE = new Dimension(BUTTON_WIDTH_BILL, BUTTON_HEIGHT);
	private static final Dimension BUTTON_PAYMENT_SIZE = new Dimension(BUTTON_WIDTH_PAYMENT, BUTTON_HEIGHT);
	private static final Dimension BUTTON_ACTION_SIZE = new Dimension(BUTTON_WIDTH, BUTTON_HEIGHT);

	private BigDecimal total = new BigDecimal(0);
	private BigDecimal bigTotal = new BigDecimal(0);
	private BigDecimal balance = new BigDecimal(0);
	private boolean insert;
	private boolean modified;
	private boolean keepDate = true;
	private boolean paid;
	private LocalDateTime today = TimeTools.getNow();

	/**
	 * thisObject
	 */
	private Bill thisBill;
    private List<ReductionPlan> applicablePlans = new ArrayList<>();
    private final PatientReductionPlanManager patientReductionPlanManager =
            Context.getApplicationContext().getBean(PatientReductionPlanManager.class);

	// Tables
	private Object[] billClasses = { Price.class, Integer.class, Double.class };
	private String[] billColumnNames = {
			MessageBundle.getMessage("angal.newbill.item.col").toUpperCase(),
			MessageBundle.getMessage("angal.common.qty.txt").toUpperCase(),
			MessageBundle.getMessage("angal.common.amount.txt").toUpperCase()
	};
	private Object[] paymentClasses = { Date.class, Double.class };

	private HospitalBrowsingManager hospitalManager = Context.getApplicationContext().getBean(HospitalBrowsingManager.class);
	private String currencyCod;
	private PriceListManager priceListManager = Context.getApplicationContext().getBean(PriceListManager.class);
	private List<Price> prcArray;
	private List<PriceList> lstArray;
	private PricesOthersManager pricesOthersManager = Context.getApplicationContext().getBean(PricesOthersManager.class);
	private List<PricesOthers> othPrices;
	private BillBrowserManager billBrowserManager = Context.getApplicationContext().getBean(BillBrowserManager.class);
	private PatientBrowserManager patientBrowserManager = Context.getApplicationContext().getBean(PatientBrowserManager.class);
	private AdmissionBrowserManager admissionBrowserManager = Context.getApplicationContext().getBean(AdmissionBrowserManager.class);
	private UserBrowsingManager userBrowserManager = Context.getApplicationContext().getBean(UserBrowsingManager.class);
	private ReductionPlanManager reductionPlanManager = Context.getApplicationContext().getBean(ReductionPlanManager.class);
    private MovWardBrowserManager movWardBrowserManager = Context.getApplicationContext().getBean(MovWardBrowserManager.class);
    private MedicalBrowsingManager medicalBrowsingManager = Context.getApplicationContext().getBean(MedicalBrowsingManager.class);

	// Prices, Items and Payments for the tables
	private List<BillItems> billItems = new ArrayList<>();
	private List<BillPayments> payItems = new ArrayList<>();
	private List<Price> prcListArray = new ArrayList<>();
	private Map<String, Price> priceHashTable;
	private int billItemsSaved;
	private int payItemsSaved;
    private List<MedicalWard> medWardList;

	private String user = UserBrowsingManager.getCurrentUser();

    private JComboBox<Object> wardComboBox;
    private JLabel wardLabel;
    private JTextField quantityTextField;
    private JTextField searchTextField;
    private Patient selectedPatient;
    private JTextField descriptionTextField;
    private JTextField priceTextField;
    private JPanel searchPanel;
    private JLabel searchLabel;
    private JLabel quantityLabel;
    private JLabel amountLabel;
    private JLabel descriptionLabel;
    private BillItems selectedBillItem = null;
    private List<BillItems> originalBillItems;

    private JButton JButtonAddGroup;
    private JButton jButtonRemoveAllItem;
	public boolean hasBillGuarantor() {
		return GeneralData.ALLOWBILLGUARANTOR;
	}

	public boolean hasPartner() {
		return GeneralData.PARTNERSMODULEENABLED;
	}

	public PatientBillEdit() {
		thisBill = new Bill();
		PatientBillEdit pbe = new PatientBillEdit(null, thisBill, true);
		pbe.setVisible(true);
	}

	public PatientBillEdit(JFrame owner, Patient patient) {
		super(owner, true);
		thisBill = new Bill();
		loadApplicablePlans(patient);
		loadDataset();
		initData(thisBill, true);
		initComponents();
		setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
		setLocationRelativeTo(null);
		setResizable(false);
		addWindowListener(new WindowAdapter() {

			@Override
			public void windowOpened(WindowEvent e) {
				patientSelected(patient);
			}
		});
	}

	public PatientBillEdit(JFrame owner, Bill bill, boolean inserting) {
		super(owner, true);
		loadDataset();
		initData(bill, inserting);
		initComponents();
		setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
		setLocationRelativeTo(null);
		setResizable(false);
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowOpened(WindowEvent e) {
				if (!insert) {
					checkBill();
				}
			}
		});
	}

	private void loadDataset() {
		try {
			this.prcArray = priceListManager.getPrices();
			this.lstArray = priceListManager.getLists();
			this.othPrices = pricesOthersManager.getOthers();
		} catch (OHServiceException e) {
			OHServiceExceptionUtil.showMessages(e, this);
		}
	}

    private void initData(Bill bill, boolean inserting) {
        insert = inserting;
        if (insert) {
            thisBill = new Bill();
			thisBill.setDate(today.withSecond(0).withNano(0));
            thisBill.setPriceList(lstArray.get(0));
        } else {
            try {
                thisBill = (Bill) bill.clone();
                if (thisBill.getBillPatient() != null && thisBill.getBillPatient().getCode() != 0) {
                    updatePrescriptionButtonVisibility();
                }
                loadApplicablePlans(thisBill.getBillPatient());
                try {
                    billItems = billBrowserManager.bundleBillItems(thisBill.getId());
                    payItems = billBrowserManager.getPayments(thisBill.getId());
                    applyReductionToBillItems();
                } catch (OHServiceException e) {
                    OHServiceExceptionUtil.showMessages(e, this);
                }
                originalBillItems = billItems;
            } catch (CloneNotSupportedException cnse) {
                LOGGER.debug("CloneNotSupportedException", cnse);
            }
        }
        setPriceListArray();
        setCurrencyCode();
        updateTotals();
    }

    private void applyReductionToBillItems() {

        if (applicablePlans.isEmpty() || billItems == null) return;

        for (BillItems item : billItems) {

            try {

                Price price = getPriceFromBillItem(item);

                if (price == null) continue;

                Price priceCopy = createPriceCopy(price);
                Price reducedPrice = applyReduction(priceCopy);

                item.setItemAmount(reducedPrice != null ? reducedPrice.getPrice() : price.getPrice());

            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    private Price getPriceFromBillItem(BillItems item) {
        if (item == null) {
            return null;
        }

        String itemCode = item.getItemId();
        if (itemCode == null || itemCode.isEmpty()) {
            itemCode = item.getPriceID();
        }
        if (itemCode == null || itemCode.isEmpty()) {
            return null;
        }

        if (item.getItemGroup() != null) {
            Price price = getPrice(itemCode, item.getItemGroup());
            if (price != null) {
                return price;
            }
        }
        return getPrice(item.getPriceID());
    }

    private Price createPriceCopy(Price original) {
        if (original == null) return null;
        Price copy = new Price();
        copy.setId(original.getId());
        copy.setGroup(original.getGroup());
        copy.setItem(original.getItem());
        copy.setDesc(original.getDesc());
        copy.setPrice(original.getPrice());
    
        if (original.getList() != null) {
            copy.setList(original.getList());
        }
        return copy;
    }

    private Price applyReduction(Price price) {
        if (price == null || applicablePlans.isEmpty()) {
            return price;
        }
        // returns a reduced copy: the prices of the list are never modified
        return patientReductionPlanManager.getReducedPrice(price, applicablePlans);
    }

    /**
     * Loads the reduction plans of the patient that apply at the bill date.
     */
    private void loadApplicablePlans(Patient patient) {
        applicablePlans = new ArrayList<>();
        if (patient == null || patient.getCode() == null || patient.getCode() == 0) {
            return;
        }
        try {
            applicablePlans = patientReductionPlanManager.getApplicableReductionPlans(patient.getCode(),
                    thisBill != null ? thisBill.getDate() : null);
        } catch (OHServiceException e) {
            OHServiceExceptionUtil.showMessages(e, this);
        }
    }

    /**
     * @return the reduction plan that gave the biggest reduction on the bill items, stored on the bill
     *         ({@code null} if no plan applies)
     */
    private ReductionPlan getMainReductionPlan() {
        if (applicablePlans.isEmpty() || billItems == null) {
            return null;
        }
        java.util.Map<ReductionPlan, Double> discounts = new java.util.HashMap<>();
        for (BillItems item : billItems) {
            Price price = getPriceFromBillItem(item);
            if (price == null) {
                continue;
            }
            AppliedReduction reduction = patientReductionPlanManager.resolveReduction(applicablePlans, price.getGroup(), price.getItem());
            if (reduction != null && price.getPrice() != null) {
                double discount = (price.getPrice() - reduction.apply(price.getPrice())) * item.getItemQuantity();
                discounts.merge(reduction.reductionPlan(), discount, Double::sum);
            }
        }
        return discounts.entrySet().stream()
                .max(java.util.Map.Entry.comparingByValue())
                .map(java.util.Map.Entry::getKey)
                .orElse(null);
    }

    private BillItems buildBillItem(
            Price originalPrice,
            int quantity,
            String displayDescription
    ) throws OHServiceException {

        if (originalPrice == null) {
            return null;
        }

        Price priceCopy = createPriceCopy(originalPrice);
        Price price = applyReduction(priceCopy);
        if (price == null) {
            price = priceCopy;
        }

        boolean stockMovementEnabled = GeneralData.STOCKMVTONBILLSAVE;

        if ("MED".equals(price.getGroup()) && stockMovementEnabled) {

            MedicalWard medicalWard = getMedicalWard(price);

            if (medicalWard == null) {
                MessageDialog.error(this, "angal.newbill.stocknotavailableforitem");
                return null;
            }

            if (!containPrice(price, quantity)) {
                MessageDialog.error(this, "angal.newbill.qtynotinstock");
                return null;
            }
        }

        BillItems billItem = new BillItems(
                0,
                thisBill,
                true,
                originalPrice.getGroup() + originalPrice.getItem(),
                originalPrice.getDesc(),
                price.getPrice(),
                quantity
        );

        billItem.setItemId(price.getItem());

        if ("MED".equals(price.getGroup())) {

            MedicalWard medicalWard = getMedicalWard(price);

            if (medicalWard != null) {
                billItem.setItemDisplayCode(
                        medicalWard.getMedical().getProdCode()
                );
            }

        } else if ("OTH".equals(price.getGroup())) {

            List<PricesOthers> others = pricesOthersManager.getOthers();

            final int itemId = Integer.parseInt(price.getItem());

            PricesOthers other = others.stream()
                    .filter(o -> o.getId() == itemId)
                    .findFirst()
                    .orElse(null);

            if (other != null) {

                billItem.setItemDisplayCode(other.getCode());

                if (other.isDischarge()) {
                    billItem.setItemAmount(
                            -Math.abs(billItem.getItemAmount())
                    );
                }

                if (other.isUndefined()) {

                    Icon icon = new ImageIcon("rsc/icons/money_dialog.png");

                    String value = (String) JOptionPane.showInputDialog(
                            this,
                            MessageBundle.getMessage("angal.newbill.howmuchisit.txt"),
                            MessageBundle.getMessage("angal.common.undefined.txt"),
                            JOptionPane.PLAIN_MESSAGE,
                            icon,
                            null,
                            "0"
                    );

                    if (value == null || value.trim().isEmpty()) {
                        return null;
                    }

                    try {
                        billItem.setItemAmount(
                                Double.parseDouble(value)
                        );
                    } catch (Exception ex) {
                        MessageDialog.error(this, "angal.newbill.invalidpricepleasetryagain");
                    }
                }
            }

        } else {

            billItem.setItemDisplayCode(displayDescription);
        }

		billItem.setItemGroup(price.getGroup());

        return billItem;
	}

    private double getVariablePriceAmount(Price price, double listPrice) {
        if (price == null || !price.isVariable() || isUndefinedOther(price)) {
            return listPrice;
        }

        Icon icon = new ImageIcon("rsc/icons/money_dialog.png");
        String value = (String) JOptionPane.showInputDialog(
                this,
                MessageBundle.getMessage("angal.newbill.howmuchisit.txt") + " - " + price.getDesc(),
                MessageBundle.getMessage("angal.priceslist.variable.txt"),
                JOptionPane.PLAIN_MESSAGE,
                icon,
                null,
                String.valueOf(listPrice)
        );

        if (value == null || value.trim().isEmpty()) {
            return listPrice;
        }

        try {
            double amount = Double.parseDouble(value.replace(',', '.').trim());
            if (amount < 0) {
                MessageDialog.error(this, "angal.priceslist.negativepricenotallowed.msg");
                return listPrice;
            }
            return amount;
        } catch (NumberFormatException e) {
            MessageDialog.error(this, "angal.newbill.invalidpricepleasetryagain.msg");
            return listPrice;
        }
    }

    private boolean isUndefinedOther(Price price) {
        if (price == null || !"OTH".equals(price.getGroup()) || price.getItem() == null) {
            return false;
        }
        try {
            int id = Integer.parseInt(price.getItem());
            return othPrices != null && othPrices.stream()
                    .anyMatch(other -> other.getId() == id && other.isUndefined());
        } catch (NumberFormatException e) {
            return false;
        }
    }

	private void setCurrencyCode() {
		try {
			if (thisBill != null && thisBill.isList() && thisBill.getPriceList() != null && thisBill.getPriceList().getCurrency() != null
							&& !thisBill.getPriceList().getCurrency().isEmpty()) {
				this.currencyCod = thisBill.getPriceList().getCurrency();

			} else if (!lstArray.get(0).getCurrency().isEmpty()) {
				this.currencyCod = lstArray.get(0).getCurrency();
			} else {
				this.currencyCod = hospitalManager.getHospitalCurrencyCod();
			}
		} catch (OHServiceException e) {
			OHServiceExceptionUtil.showMessages(e, this);
		}
	}

	private void updateGUI() {
		setJButtonTrashPatient();
        setSelectedWard();
		setPatientTextField();
		setJButtonPickPatient();
        setJButtonPrintBill();
        updateRemovePaymentButtonVisibility();
		setJTableBigTotal();
		setJTableBill();
		setJTableTotal();
		setJTablePayment();
		setJTableBalance();
	}

    private void updateTitle() {
        if (insert) {
            setTitle(MessageBundle.getMessage("angal.patientbill.newpatientbill.title"));
        } else {
            setTitle(MessageBundle.formatMessage("angal.patientbill.editpatientbill.fmt.title", thisBill.getId()));
        }
    }

    private void initComponents() {
        add(getJPanelTop(), BorderLayout.NORTH);
        add(getJPanelData(), BorderLayout.CENTER);
        add(getJPanelButtons(), BorderLayout.EAST);
        updateTitle();
        pack();
        Dimension size = getSize();
        setMinimumSize(new Dimension(size.width, size.height + 10));
    }

	private void checkBill() {
		if (thisBill.isList()) {
			Optional<PriceList> priceList = lstArray.stream().filter(pl -> pl.getId() == thisBill.getPriceList().getId()).findFirst();

			if (priceList.isEmpty()) {
				Icon icon = new ImageIcon("rsc/icons/list_dialog.png");
				PriceList list = (PriceList) JOptionPane.showInputDialog(this,
						MessageBundle.getMessage("angal.newbill.thepricelistassociatedwiththisbillnolongerexists.msg"),
						MessageBundle.getMessage("angal.newbill.selectapricelist.title"), JOptionPane.OK_OPTION, icon, lstArray.toArray(), "");
				if (list == null) {
					MessageDialog.warning(this, "angal.newbill.nopricelistselectedwillbeused.fmt.msg", lstArray.get(0).getName());
					list = lstArray.get(0);
				}

				thisBill.setPriceList(list);
				thisBill.setListName(list.getName());
				modified = true;
			} else {
				PriceList priceListFound = priceList.get();
				if (!priceListFound.getCurrency().equals("") && !priceListFound.getCurrency().equals(this.currencyCod)) {
					MessageDialog.info(this,
							MessageBundle.formatMessage("angal.newbill.thepricelistcurrencycodehaschangedarrow.fmt.msg",
									priceListFound.getCurrency(), this.currencyCod));
					setCurrencyCodeFromList(priceListFound);
				}
			}
		}

		List<String> notFoundPriceList = new ArrayList<>();
		List<String> changedPriceList = new ArrayList<>();
		for (BillItems item : billItems) {
			if (item.isPrice()) {
				String itemCode = item.getItemId();
				if (itemCode == null || itemCode.isEmpty()) {
					itemCode = item.getPriceID();
				}
				Price p = item.getPriceID() == null || item.getPriceID().isEmpty()
						? null
						: getPrice(item.getPriceID());
				if (p == null && item.getItemGroup() != null && itemCode != null) {
					p = getPrice(itemCode, item.getItemGroup());
				}
				if (p == null) {
					notFoundPriceList.add(item.getItemDescription());
					item.setPriceID("");
					item.setPrice(false);
					modified = true;
				} else if (!p.isVariable() && (!item.getItemDescription().equals(p.getDesc()) || !p.getPrice().equals(item.getItemAmount()))) {
					changedPriceList.add(item.getItemDescription());
				}
			}
		}

		if (!notFoundPriceList.isEmpty() && !changedPriceList.isEmpty()) {
			int ok = MessageDialog.yesNo(this, createMessage(notFoundPriceList, changedPriceList));
			if (ok == JOptionPane.OK_OPTION) {
				updatePrices();
			}
		} else if (!notFoundPriceList.isEmpty()) {
			MessageDialog.warning(this,
					MessageBundle.formatMessage("angal.newbill.somepricesnotfound.fmt.msg", String.join(", ", notFoundPriceList)));
		} else if (!changedPriceList.isEmpty()) {
			int ok = MessageDialog.yesNo(this, "angal.newbill.somepriceshavebeenchangeddoyouwanttoupdatetheitemsprices.fmt.msg", String.join(", ", changedPriceList));
			if (ok == JOptionPane.OK_OPTION) {
				updatePrices();
			}
		}

		if (thisBill.isPatient()) {
			Patient patient = null;
			try {
				patient = patientBrowserManager.getPatientById(thisBill.getBillPatient().getCode());
			} catch (OHServiceException ohServiceException) {
				MessageDialog.showExceptions(ohServiceException);
			}
			if (patient != null) {
				setPatientSelected(patient);
				Admission currentAdmission = admissionBrowserManager.getCurrentAdmission(patient);

				Icon icon = UIManager.getIcon("OptionPane.warningIcon");
				if (thisBill.getAdmission() == null && currentAdmission != null) {
					int ok = MessageDialog.yesNo(this, icon,
							"angal.newbill.thispatientisadmittednowdoyouwanttolinkthisbilltothecurrentadmission.msg");
					if (ok == JOptionPane.OK_OPTION) {
						thisBill.setAdmission(currentAdmission);
						modified = true;
					}
				}
				if (thisBill.getAdmission() != null && currentAdmission == null) {
					int ok = MessageDialog.yesNo(this, icon,
							"angal.newbill.thispatientisnolongeradmitteddoyouwanttounlinkthisbillfromthepreviousadmission.msg");
					if (ok == JOptionPane.OK_OPTION) {
						thisBill.setAdmission(currentAdmission);
						modified = true;
					}
				}
				if (thisBill.getAdmission() != null && currentAdmission != null && thisBill.getAdmission().getId() != currentAdmission.getId()) {
					int ok = MessageDialog.yesNo(this, icon,
							"angal.newbill.thisbillwaslinkedtoapreviousadmissiondoyouwanttolinkittothecurrentadmissioninstead.msg");
					if (ok == JOptionPane.OK_OPTION) {
						thisBill.setAdmission(currentAdmission);
						modified = true;
					}
				}
				if (thisBill.getAdmission() != null && currentAdmission != null && !thisBill.getAdmission().getWard().equals(currentAdmission.getWard())) {
					MessageDialog.info(this,
							MessageBundle.formatMessage("angal.newbill.thepatienthaschangedwardsarrow.fmt.msg",
									thisBill.getAdmission().getWard(), currentAdmission.getWard()));
				}
			} else {
				MessageDialog.warning(this, "angal.newbill.patientassociatedwiththisbillnolongerexists.msg");
				thisBill.setIsPatient(false);
				thisBill.getBillPatient().setCode(0);
				thisBill.setAdmission(null);
				modified = true;
			}
		}
		updateGUI();
	}

	private Price getPrice(String priceID) {
		return priceHashTable.get(thisBill.getPriceList().getId() + priceID);
	}

	private void updatePrices() {
		for (BillItems item : billItems.parallelStream().filter(BillItems::isPrice).collect(Collectors.toList())) {
			Price p = getPrice(item.getPriceID());
			if (p != null && !p.isVariable() && (!item.getItemDescription().equals(p.getDesc()) || !p.getPrice().equals(item.getItemAmount()))) {
				item.setItemDescription(p.getDesc());
				item.setItemAmount(p.getPrice());
				modified = true;
			}
		}
		updateTotals();
	}

	private String createMessage(List<String> notFoundPriceList, List<String> changedPriceList) {
		return MessageBundle.formatMessage("angal.newbill.somepricesnotfoundandsomeotherchangeddoyouwanttoupdatetheitemsprices.fmt.msg",
				String.join(", ", notFoundPriceList), String.join(", ", changedPriceList));
	}

	private JPanel getJPanelData() {
		if (jPanelData == null) {
			jPanelData = new JPanel();
			jPanelData.setLayout(new BoxLayout(jPanelData, BoxLayout.Y_AXIS));
			jPanelData.add(getJScrollPaneTotal());
			jPanelData.add(getJScrollPaneBill());
			jPanelData.add(getJScrollPaneBigTotal());
			jPanelData.add(getJScrollPanePayment());
			jPanelData.add(getJScrollPaneBalance());
		}
		return jPanelData;
	}

	private JPanel getJPanelWardAndGuarantor() {
		if (jPanelPrice == null) {
			jPanelPrice = new JPanel();
			jPanelPrice.setLayout(new FlowLayout(FlowLayout.LEFT));
            jPanelPrice.add(getJLabelWard());
            jPanelPrice.add(getWardComboBox());
			if (hasBillGuarantor()) {
				jPanelPrice.add(getJLabelGuarantor());
				jPanelPrice.add(getJComboBoxGuarantor());
			}
		}
		return jPanelPrice;
	}

	private JPanel getJPanelPatient() {
		if (jPanelPatient == null) {
			jPanelPatient = new JPanel();
			jPanelPatient.setLayout(new FlowLayout(FlowLayout.LEFT));
			jPanelPatient.add(getPatientLabel());
			jPanelPatient.add(getPatientTextField());
			jPanelPatient.add(getJButtonPickPatient());
			jPanelPatient.add(getJButtonTrashPatient());
            jPanelPatient.add(getJLabelPriceList());
            jPanelPatient.add(getJComboBoxPriceList());
		}
		return jPanelPatient;
	}

    private JPanel getSearchPanel() {

        if (searchPanel == null) {

            searchPanel = new JPanel(new GridBagLayout());
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(2,5,2,5);
            gbc.fill = GridBagConstraints.HORIZONTAL;

            // ---------- ROW 0 : LABELS ----------

            gbc.gridy = 0;

            gbc.gridx = 0;
            searchPanel.add(getSearchLabel(), gbc);

            gbc.gridx = 1;
            searchPanel.add(getDescriptionLabel(), gbc);

            gbc.gridx = 2;
            searchPanel.add(getQuantityLabel(), gbc);

            gbc.gridx = 3;
            searchPanel.add(getAmountLabel(), gbc);

            // ---------- ROW 1 : TEXTFIELDS ----------

            gbc.gridy = 1;

            gbc.gridx = 0;
            searchPanel.add(getJTextFieldSearch(), gbc);

            gbc.gridx = 1;
            gbc.weightx = 1;
            searchPanel.add(getDescriptionTextField(), gbc);

            gbc.gridx = 2;
            gbc.weightx = 0;
            searchPanel.add(getQuantityTextField(), gbc);

            gbc.gridx = 3;
            searchPanel.add(getPriceTextField(), gbc);
        }

        return searchPanel;
    }

    private JLabel getSearchLabel() {
        if (searchLabel == null) {
            searchLabel = new JLabel(MessageBundle.getMessage("angal.newbill.recherche"));
            searchLabel.setFont(new Font("Tahoma", Font.BOLD, 12));
        }
        return searchLabel;
    }

    private JLabel getQuantityLabel() {
        if (quantityLabel == null) {
            quantityLabel = new JLabel(MessageBundle.getMessage("angal.newbill.qty"));
            quantityLabel.setFont(new Font("Tahoma", Font.BOLD, 14));
        }
        return quantityLabel;
    }

    private JLabel getAmountLabel() {
        if (amountLabel == null) {
            amountLabel = new JLabel(MessageBundle.getMessage("angal.newbill.amount"));
            amountLabel.setFont(new Font("Tahoma", Font.BOLD, 14));
        }
        return amountLabel;
    }

    private JLabel getDescriptionLabel() {
        if (descriptionLabel == null) {
            descriptionLabel = new JLabel(MessageBundle.getMessage("angal.newbill.description"));
            descriptionLabel.setFont(new Font("Tahoma", Font.BOLD, 12));
        }
        return descriptionLabel;
    }

    private JTextField getJTextFieldSearch() {

        if (searchTextField == null) {

            searchTextField = new JTextField(15);
            searchTextField.setEnabled(true);

            searchTextField.addKeyListener(new KeyAdapter() {

                @Override
                public void keyPressed(KeyEvent e) {

                    switch (e.getKeyCode()) {

                        case KeyEvent.VK_ENTER:
                            if (!searchTextField.getText().isEmpty()) {
                                searchItem();
                            }
                            break;

                        case KeyEvent.VK_TAB:
                            searchItem();
                            break;

                        case KeyEvent.VK_ESCAPE:
                            selectedBillItem = null;
                            loadFields();
                            break;
                    }
                }
            });

            searchTextField.addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) {
                    searchTextField.selectAll();
                }
            });
        }

        // enforce it every time the getter is called
        searchTextField.setEnabled(true);

        return searchTextField;
    }

    private JTextField getDescriptionTextField() {

        if (descriptionTextField == null) {
            descriptionTextField = new JTextField(10);
            descriptionTextField.setEnabled(false);
        }

        return descriptionTextField;
    }

    private JTextField getQuantityTextField() {

        if (quantityTextField == null) {

            quantityTextField = new JTextField(10);
            quantityTextField.setHorizontalAlignment(JTextField.RIGHT);

            quantityTextField.addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) {
                    quantityTextField.selectAll();
                }
            });

            quantityTextField.addKeyListener(new KeyAdapter() {

                @Override
                public void keyPressed(KeyEvent e) {

                    switch (e.getKeyCode()) {

                        case KeyEvent.VK_ENTER:
                            if (updateBillItem()) {
                                selectedBillItem = null;
                                loadFields();
                                updateTotals();
                                updateGUI();
                            }
                            break;

                        case KeyEvent.VK_ESCAPE:
                            selectedBillItem = null;
                            loadFields();
                            break;
                    }
                }
            });
        }

        return quantityTextField;
    }

    private boolean updateBillItem() {
        if(selectedBillItem == null){
            return false;
        }
        String strQty = quantityTextField.getText();
        if (strQty == null || strQty.trim().isEmpty()) {
            JOptionPane.showMessageDialog(PatientBillEdit.this,
                    MessageBundle.getMessage("angal.medicalstockwardedit.invalidquantitypleasetryagain"), //$NON-NLS-1$
                    MessageBundle.getMessage("angal.medicalstockwardedit.invalidquantity"), //$NON-NLS-1$
                    JOptionPane.ERROR_MESSAGE);
            return false;
        }

        int qty = 1;

        try {
            strQty=strQty.replaceAll(",", ".");
            qty = Integer.parseInt(strQty);
        } catch (NumberFormatException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(PatientBillEdit.this,
                    MessageBundle.getMessage("angal.medicalstockwardedit.invalidquantitypleasetryagain"),
                    MessageBundle.getMessage("angal.medicalstockwardedit.invalidquantity"),
                    JOptionPane.ERROR_MESSAGE);
            return false;
        }

        if (qty <= 0) {
            JOptionPane.showMessageDialog(PatientBillEdit.this,
                    MessageBundle.getMessage("angal.medicalstockwardedit.invalidquantitypleasetryagain"),
                    MessageBundle.getMessage("angal.medicalstockwardedit.invalidquantity"),
                    JOptionPane.ERROR_MESSAGE);
            return false;
        }

        String strPrice = priceTextField.getText();

        double price = 0;
        try {
            if (strPrice == null) {
                JOptionPane.showMessageDialog(PatientBillEdit.this,
                        MessageBundle.getMessage("angal.medicalstockwardedit.invalidquantitypleasetryagain"),
                        MessageBundle.getMessage("angal.medicalstockwardedit.invalidquantity"),
                        JOptionPane.ERROR_MESSAGE);
                return false;
            }

            price = Double.parseDouble(strPrice);

        } catch (Exception eee) {
            JOptionPane.showMessageDialog(PatientBillEdit.this,
                    MessageBundle.getMessage("angal.newbill.invalidpricepleasetryagain"),
                    MessageBundle.getMessage("angal.newbill.invalidprice"),
                    JOptionPane.ERROR_MESSAGE);
            return false;
        }

        Price medPrice = getPrice(selectedBillItem.getPriceID());

        if(medPrice !=null && medPrice.getGroup().equals("MED")){
            if(GeneralData.STOCKMVTONBILLSAVE){
                if(selectedBillItem.getId() > 0) {

                    BillItems originalItem = originalBillItems.stream().filter(
                            bi -> bi.getId() == selectedBillItem.getId()
                    ).toList().get(0);

                    double diffQty = qty - originalItem.getItemQuantity();

                    if (diffQty > 0) {
                        if(!containPrice(medPrice, diffQty)){
                            JOptionPane.showMessageDialog(PatientBillEdit.this,
                                    MessageBundle.getMessage("angal.newbill.qtynotinstock"),
                                    MessageBundle.getMessage("angal.medicalstockwardedit.invalidquantity"),
                                    JOptionPane.ERROR_MESSAGE);
                            return false;
                        }
                    }
                } else {
                    if(!containPrice(medPrice, qty)){
                        JOptionPane.showMessageDialog(PatientBillEdit.this,
                                MessageBundle.getMessage("angal.newbill.qtynotinstock"),
                                MessageBundle.getMessage("angal.medicalstockwardedit.invalidquantity"),
                                JOptionPane.ERROR_MESSAGE);
                        return false;
                    }
                }

            }
        }
        this.selectedBillItem.setItemAmount(price);
        this.selectedBillItem.setItemQuantity(qty);

        boolean isNewItem = true;
        for (BillItems bi : billItems) {
            if (bi == selectedBillItem) {
                isNewItem = false;
                break;
            }
        }
        if (isNewItem) {
            billItems.add(selectedBillItem);
        }

        jTableBill.updateUI();
        updateTotals();

        this.modified = true;

        return true;
    }

    private JTextField getPriceTextField() {
        if (priceTextField == null) {
            priceTextField = new JTextField();
            priceTextField.setColumns(10);
        }
        priceTextField.addFocusListener(new FocusListener() {

            @Override
            public void focusLost(FocusEvent e) {
            }

            @Override
            public void focusGained(FocusEvent e) {
                priceTextField.selectAll();

            }
        });
        priceTextField.addKeyListener(new KeyListener() {

            @Override
            public void keyTyped(KeyEvent e) {
            }

            @Override
            public void keyReleased(KeyEvent e) {
            }

            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {

                    if(updateBillItem()){
                        PatientBillEdit.this.selectedBillItem = null;
                        loadFields();
                        updateGUI();
                    }
                }
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    PatientBillEdit.this.selectedBillItem = null;
                    loadFields();
                }
            }
        });
        priceTextField.setHorizontalAlignment(JTextField.RIGHT);
        return priceTextField;
    }

	private JLabel getPatientLabel() {
		if (jLabelPatient == null) {
			jLabelPatient = new JLabel(MessageBundle.getMessage("angal.common.patient.txt"));
			jLabelPatient.setPreferredSize(LABELS_DIMENSION);
		}
		return jLabelPatient;
	}

	private JTextField getPatientTextField() {
		if (jTextFieldPatient == null) {
			jTextFieldPatient = new JTextField();
			jTextFieldPatient.setText("");
			jTextFieldPatient.setPreferredSize(PATIENT_DIMENSION);

            jTextFieldPatient.addActionListener(actionEvent -> {
                String text = jTextFieldPatient.getText().trim();

                if (!text.isEmpty()) {
					SelectPatient dialog = new SelectPatient(
                            (JDialog) SwingUtilities.getWindowAncestor(jTextFieldPatient),
                            text,
                            true
					);

                    dialog.setVisible(true);

                    Patient patient = dialog.getPatient();

                    if (patient != null) {
                        patientSelected(patient);
                        if (!thisBill.isPatient()) {
                            jTextFieldPatient.setText("");
                        }
                    }

                    jTextFieldPatient.requestFocus();
                }
            });
		}
		setPatientTextField();
		return jTextFieldPatient;
	}

	private void setPatientTextField() {
		if (thisBill.isPatient()) {
			jTextFieldPatient.setText(thisBill.getPatName());
			jTextFieldPatient.setEnabled(false);
		} else {
			jTextFieldPatient.setEnabled(true);
		}
	}

	private JLabel getJLabelPriceList() {
		if (jLabelPriceList == null) {
			jLabelPriceList = new JLabel(MessageBundle.getMessage("angal.newbill.list.txt"));
			jLabelPriceList.setPreferredSize(LABELS_DIMENSION);
		}
		return jLabelPriceList;
	}

	private JComboBox<PriceList> getJComboBoxPriceList() {
		if (jComboBoxPriceList == null) {
			jComboBoxPriceList = new JComboBox<>();
			PriceList list = null;
			for (PriceList lst : lstArray) {

				jComboBoxPriceList.addItem(lst);

				if (!insert) {
					if (lst.getId() == thisBill.getPriceList().getId()) {
						list = lst;
					}
				}
			}
			if (list != null) {
				jComboBoxPriceList.setSelectedItem(list);
				setCurrencyCodeFromList(list);
			}
			jComboBoxPriceList.addActionListener(actionEvent -> {

				PriceList selectedPricelist = (PriceList) jComboBoxPriceList.getSelectedItem();
				thisBill.setPriceList(selectedPricelist);
				thisBill.setIsList(true);
				setCurrencyCodeFromList(selectedPricelist);
				setPriceListArray();
				checkBill();
				updateGUI();
			});
		}
		return jComboBoxPriceList;
	}

	private void setPriceListArray() {
		this.prcListArray = this.prcArray.stream().filter(price -> price.getList().getId() == thisBill.getPriceList().getId()).collect(Collectors.toList());

		priceHashTable = prcListArray.stream().collect(
				Collectors.toMap(price -> price.getList().getId() + price.getGroup() + price.getItem(), price -> price, (a, b) -> b, HashMap::new));
	}

	private void setCurrencyCodeFromList(PriceList list) {
		String currency = list.getCurrency();
		if (!currency.isBlank()) {
			this.currencyCod = currency;
		}
	}

	private JLabel getJLabelWard() {
		if (jLabelWard == null) {
			jLabelWard = new JLabel();
			jLabelWard = new JLabel(MessageBundle.getMessage("angal.newbill.ward.label"));
		}
		return jLabelWard;
	}

	private void setSelectedWard() {
		Admission admission = thisBill.getAdmission();
		if (admission != null) {
			wardComboBox.setSelectedItem(admission.getWard().getDescription());
		}
	}

	private GoodDateTimeToggleChooser getJCalendarDate() {
		if (jCalendarDate == null) {
			if (insert) {
                jCalendarDate = new GoodDateTimeToggleChooser(today, false);
            } else {
                jCalendarDate = new GoodDateTimeToggleChooser(thisBill.getDate() != null ? thisBill.getDate() : today, false);
                today = thisBill.getDate() != null ? thisBill.getDate() : today;
            }
			jCalendarDate.addDateTimeChangeListener(event -> {
				DateChangeEvent dateChangeEvent = event.getDateChangeEvent();
				TimeChangeEvent timeChangeEvent = event.getTimeChangeEvent();
				if (dateChangeEvent != null) {
					// if the time is blank set it to the current time; otherwise leave it alone
					TimePicker timePicker = event.getTimePicker();
					if (timePicker.getTime() == null) {
						timePicker.setTime(LocalTime.now());
					}
				}
				if (!insert) {
					LocalDateTime date = thisBill.getDate();
					boolean isUnchanged = true;
					if (dateChangeEvent != null) {
						isUnchanged = date.toLocalDate().isEqual(dateChangeEvent.getNewDate());
					}
					LocalTime billTime = LocalTime.of(date.getHour(), date.getMinute());
					if (timeChangeEvent != null) {
						isUnchanged = timeChangeEvent.getNewTime().equals(billTime);
					}
					if (keepDate && !isUnchanged) {
						int ok = MessageDialog.yesNo(this, "angal.newbill.doyouwanttochangetheoriginaldate.msg");
						if (ok == JOptionPane.YES_OPTION) {
							keepDate = false;
							modified = true;
							thisBill.setDate(jCalendarDate.getLocalDateTime());
						} else {
							Runnable resetDateTime = () -> jCalendarDate.setDateTime(date);
							SwingUtilities.invokeLater(resetDateTime);
						}
					}
				}
			});
		}
		return jCalendarDate;
	}

	private JLabel getJLabelGuarantor() {
		if (jLabelGuarantor == null) {
			jLabelGuarantor = new JLabel(MessageBundle.getMessage("angal.newbill.selectguarantor.label"));
		}
		return jLabelGuarantor;
	}

	private JLabel getJLabelDate() {
		if (jLabelDate == null) {
			jLabelDate = new JLabel(MessageBundle.getMessage("angal.common.date.txt"));
			jLabelDate.setPreferredSize(LABELS_DIMENSION);
		}
		return jLabelDate;
	}

	private JComboBox<User> getJComboBoxGuarantor() {
		if (jComboBoxGuarantor == null) {
			jComboBoxGuarantor = new JComboBox<>();
			try {
				List<User> users = userBrowserManager.getUser();
				jComboBoxGuarantor.addItem(null);
				for (User user : users) {
					jComboBoxGuarantor.addItem(user);
				}

				if (thisBill != null) {
					jComboBoxGuarantor.setSelectedItem(thisBill.getGuarantor());
				}
			} catch (OHServiceException e) {
				OHServiceExceptionUtil.showMessages(e);
			}
			jComboBoxGuarantor.setPreferredSize(new Dimension(150, 25));
			jComboBoxGuarantor.setFont(new Font("Arial", Font.PLAIN, 14));
		}
		return jComboBoxGuarantor;
	}

	private JPanel getJPanelDate() {
		if (jPanelDate == null) {
			jPanelDate = new JPanel();
			jPanelDate.setLayout(new FlowLayout(FlowLayout.LEFT));
			jPanelDate.add(getJLabelDate());
			jPanelDate.add(getJCalendarDate());
			if (!GeneralData.getGeneralData().getSINGLEUSER()) {
				jPanelDate.add(getJLabelUser());
			}
		}
		return jPanelDate;
	}

	private JLabel getJLabelUser() {
		if (jLabelUser == null) {
			jLabelUser = new JLabel(MainMenu.getUser().getUserName());
			jLabelUser.setPreferredSize(USER_DIMENSION);
			jLabelUser.setHorizontalAlignment(SwingConstants.RIGHT);
			jLabelUser.setForeground(Color.BLUE);
			jLabelUser.setFont(new Font(jLabelUser.getFont().getName(), Font.BOLD, jLabelUser.getFont().getSize() + 2));
		}
		return jLabelUser;
	}

	private JButton getJButtonTrashPatient() {
		if (jButtonTrashPatient == null) {
			jButtonTrashPatient = new JButton();
			jButtonTrashPatient.setPreferredSize(new Dimension(25, 25));
			jButtonTrashPatient.setIcon(new ImageIcon("rsc/icons/remove_patient_button.png"));
			jButtonTrashPatient.setToolTipText(MessageBundle.getMessage("angal.newbill.removethepatientassociatedwiththisbill.tooltip"));
			if (thisBill.getBillPatient() == null) {
				jButtonTrashPatient.setEnabled(false);
			}
			jButtonTrashPatient.addActionListener(actionEvent -> {
				thisBill.setBillPatient(null);
				thisBill.setIsPatient(false);
				thisBill.setPatName("");
				thisBill.setAdmission(null);
				jTextFieldPatient.setText("");
				jTextFieldPatient.setEnabled(true);
				jButtonPickPatient.setText(MessageBundle.getMessage("angal.newbill.findpatient.btn"));
				jButtonPickPatient.setToolTipText(MessageBundle.getMessage("angal.newbill.associateapatientwiththisbill.tooltip"));
				jButtonTrashPatient.setEnabled(false);
				selectedPatient = null;
				modified = true;
				updateGUI();
			});
		}
		return jButtonTrashPatient;
	}

	private void setJButtonTrashPatient() {
		if (!thisBill.isPatient()) {
			jButtonTrashPatient.setEnabled(false);
		}
	}

	private JButton getJButtonPickPatient() {
		if (jButtonPickPatient == null) {
			jButtonPickPatient = new JButton(MessageBundle.getMessage("angal.newbill.findpatient.btn"));
			jButtonPickPatient.setPreferredSize(new Dimension(150, 25));
			jButtonPickPatient.setMnemonic(MessageBundle.getMnemonic("angal.newbill.findpatient.btn.key"));
			jButtonPickPatient.setIcon(new ImageIcon("rsc/icons/pick_patient_button.png"));
			jButtonPickPatient.setToolTipText(MessageBundle.getMessage("angal.newbill.associateapatientwiththisbill.tooltip"));
			jButtonPickPatient.addActionListener(actionEvent -> {

                selectedPatient = thisBill.getBillPatient();
				SelectPatient sp = new SelectPatient(this,"");
				sp.addSelectionListener(this);
				sp.pack();
				sp.setVisible(true);

                selectedPatient = sp.getPatient();
			});

		}
		setJButtonPickPatient();
		return jButtonPickPatient;
	}

	private void setJButtonPickPatient() {
		if (thisBill.isPatient()) {
			jButtonPickPatient.setText(MessageBundle.getMessage("angal.newbill.changepatient.btn"));
			jButtonPickPatient.setMnemonic(MessageBundle.getMnemonic("angal.newbill.changepatient.btn.key"));
			jButtonPickPatient.setToolTipText(MessageBundle.getMessage("angal.newbill.changethepatientassociatedwiththisbill.tooltip"));
			if (jButtonTrashPatient != null) {
				jButtonTrashPatient.setEnabled(true);
			}
		}
	}

	private void setPatientSelected(Patient patientSelected) {
		thisBill.setIsPatient(true);
        loadApplicablePlans(patientSelected);
		thisBill.setBillPatient(patientSelected);
		thisBill.setPatName(patientSelected.getName());
        selectedPatient = patientSelected;
        
        // Set default pricelist from patient's pricelist if available
        if (patientSelected.getPriceList() != null) {
            Optional<PriceList> patientPriceList = lstArray.stream()
                    .filter(pl -> pl.getId() == patientSelected.getPriceList().getId())
                    .findFirst();
            if (patientPriceList.isPresent()) {
                thisBill.setPriceList(patientPriceList.get());
                if (jComboBoxPriceList != null) {
                    jComboBoxPriceList.setSelectedItem(patientPriceList.get());
                    setCurrencyCodeFromList(patientPriceList.get());
                }
            }
        }
        updatePrescriptionButtonVisibility();
	}

	private JPanel getJPanelTop() {
		if (jPanelTop == null) {
            JPanel panel = new JPanel();
            panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
            panel.add(getJPanelPatient());
            panel.add(getSearchPanel());
			jPanelTop = new JPanel();
			jPanelTop.setLayout(new BoxLayout(jPanelTop, BoxLayout.Y_AXIS));
			jPanelTop.add(getJPanelDate(), BorderLayout.NORTH);
			jPanelTop.add(getJPanelWardAndGuarantor(), BorderLayout.CENTER);
			jPanelTop.add(panel, BorderLayout.SOUTH);
		}
		return jPanelTop;
	}

	private JScrollPane getJScrollPaneBill() {
		if (jScrollPaneBill == null) {
			jScrollPaneBill = new JScrollPane();
			jScrollPaneBill.setBorder(null);
			jScrollPaneBill.setViewportView(getJTableBill());
			Dimension size = new Dimension(PANEL_WIDTH, BILL_HEIGHT);
			jScrollPaneBill.setMaximumSize(size);
			jScrollPaneBill.setMinimumSize(size);
			jScrollPaneBill.setPreferredSize(size);
		}
		return jScrollPaneBill;
	}

	private JTable getJTableBill() {
		if (jTableBill == null) {
			jTableBill = new JTable(new BillTableModel());
			jTableBill.getColumnModel().getColumn(1).setMinWidth(QUANTITY_WIDTH);
			jTableBill.getColumnModel().getColumn(1).setMaxWidth(QUANTITY_WIDTH);
			jTableBill.getColumnModel().getColumn(2).setMinWidth(PRICE_WIDTH);
			jTableBill.getColumnModel().getColumn(2).setMaxWidth(PRICE_WIDTH);
			jTableBill.setAutoCreateColumnsFromModel(false);

            jTableBill.addMouseListener(new MouseAdapter() {
                public void mousePressed(MouseEvent evt) {
                    if (evt.getClickCount() == 2) {

                        int selectedRow = jTableBill.getSelectedRow();
                        if (selectedRow >= 0) {
                            BillItems item = billItems.get(jTableBill.getSelectedRow());
                            selectedBillItem = item;
                            loadFields();
                        }
                    }
                }
            });
		}
		return jTableBill;
	}

	private void setJTableBill() {
		jTableBill.setModel(new BillTableModel());
	}

	private JScrollPane getJScrollPaneBigTotal() {
		if (jScrollPaneBigTotal == null) {
			jScrollPaneBigTotal = new JScrollPane();
			jScrollPaneBigTotal.setViewportView(getJTableBigTotal());
			jScrollPaneBigTotal.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER);
			jScrollPaneBigTotal.setMaximumSize(BIGTOTAL_TABLE_SIZE);
			jScrollPaneBigTotal.setMinimumSize(BIGTOTAL_TABLE_SIZE);
			jScrollPaneBigTotal.setPreferredSize(BIGTOTAL_TABLE_SIZE);
		}
		return jScrollPaneBigTotal;
	}

	private JScrollPane getJScrollPaneTotal() {
		if (jScrollPaneTotal == null) {
			jScrollPaneTotal = new JScrollPane();
			jScrollPaneTotal.setViewportView(getJTableTotal());
			jScrollPaneTotal.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER);
			jScrollPaneTotal.setMaximumSize(TOTAL_TABLE_SIZE);
			jScrollPaneTotal.setMinimumSize(TOTAL_TABLE_SIZE);
			jScrollPaneTotal.setPreferredSize(TOTAL_TABLE_SIZE);
		}
		return jScrollPaneTotal;
	}

	private JTable getJTableTotal() {
		if (jTableTotal == null) {
			jTableTotal = new JTable(new JTableTotalModel());
			sizeJTableTotal();
		}
		return jTableTotal;
	}

	private void setJTableTotal() {
		jTableTotal.setModel(new JTableTotalModel());
		sizeJTableTotal();
	}

	private void sizeJTableTotal() {
		jTableTotal.getColumnModel().getColumn(1).setMinWidth(CURRENCY_CODE_WIDTH);
		jTableTotal.getColumnModel().getColumn(1).setMaxWidth(CURRENCY_CODE_WIDTH);
		jTableTotal.getColumnModel().getColumn(2).setMinWidth(PRICE_WIDTH);
		jTableTotal.getColumnModel().getColumn(2).setMaxWidth(PRICE_WIDTH);
		jTableTotal.setMaximumSize(TOTAL_TABLE_SIZE);
		jTableTotal.setMinimumSize(TOTAL_TABLE_SIZE);
		jTableTotal.setPreferredSize(TOTAL_TABLE_SIZE);
	}

	private JTable getJTableBigTotal() {
		if (jTableBigTotal == null) {
			jTableBigTotal = new JTable(new JTableBigTotalModel());
			sizeJTableBigTotal();
		}
		return jTableBigTotal;
	}

	private void setJTableBigTotal() {
		jTableBigTotal.setModel(new JTableBigTotalModel());
		sizeJTableBigTotal();
	}

	private void sizeJTableBigTotal() {
		jTableBigTotal.getColumnModel().getColumn(1).setMinWidth(CURRENCY_CODE_WIDTH);
		jTableBigTotal.getColumnModel().getColumn(1).setMaxWidth(CURRENCY_CODE_WIDTH);
		jTableBigTotal.getColumnModel().getColumn(2).setMinWidth(PRICE_WIDTH);
		jTableBigTotal.getColumnModel().getColumn(2).setMaxWidth(PRICE_WIDTH);
		jTableBigTotal.setMaximumSize(BIGTOTAL_TABLE_SIZE);
		jTableBigTotal.setMinimumSize(BIGTOTAL_TABLE_SIZE);
		jTableBigTotal.setPreferredSize(BIGTOTAL_TABLE_SIZE);
	}

	private JScrollPane getJScrollPanePayment() {
		if (jScrollPanePayment == null) {
			jScrollPanePayment = new JScrollPane();
			jScrollPanePayment.setBorder(null);
			jScrollPanePayment.setViewportView(getJTablePayment());
			Dimension size = new Dimension(PANEL_WIDTH, PAYMENT_HEIGHT);
			jScrollPanePayment.setMaximumSize(size);
			jScrollPanePayment.setMinimumSize(size);
			jScrollPanePayment.setPreferredSize(size);
		}
		return jScrollPanePayment;
	}

	private JTable getJTablePayment() {
		if (jTablePayment == null) {
			jTablePayment = new JTable(new PaymentTableModel());
			jTablePayment.getColumnModel().getColumn(1).setMinWidth(PRICE_WIDTH);
			jTablePayment.getColumnModel().getColumn(1).setMaxWidth(PRICE_WIDTH);
		}
		return jTablePayment;
	}

	private void setJTablePayment() {
		jTablePayment.setModel(new PaymentTableModel());
	}

	private JScrollPane getJScrollPaneBalance() {
		if (jScrollPaneBalance == null) {
			jScrollPaneBalance = new JScrollPane();
			jScrollPaneBalance.setViewportView(getJTableBalance());
			jScrollPaneBalance.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER);
			jScrollPaneBalance.setMaximumSize(BALANCE_TABLE_SIZE);
			jScrollPaneBalance.setMinimumSize(BALANCE_TABLE_SIZE);
			jScrollPaneBalance.setPreferredSize(BALANCE_TABLE_SIZE);
		}
		return jScrollPaneBalance;
	}

	private JTable getJTableBalance() {
		if (jTableBalance == null) {
			jTableBalance = new JTable(new JTableBalanceModel());
			sizeJTableBalance();
		}
		return jTableBalance;
	}

	private void setJTableBalance() {
		jTableBalance.setModel(new JTableBalanceModel());
		sizeJTableBalance();
	}

	private void sizeJTableBalance() {
		jTableBalance.getColumnModel().getColumn(1).setMinWidth(CURRENCY_CODE_WIDTH);
		jTableBalance.getColumnModel().getColumn(1).setMaxWidth(CURRENCY_CODE_WIDTH);
		jTableBalance.getColumnModel().getColumn(2).setMinWidth(PRICE_WIDTH);
		jTableBalance.getColumnModel().getColumn(2).setMaxWidth(PRICE_WIDTH);
		jTableBalance.setMaximumSize(BALANCE_TABLE_SIZE);
		jTableBalance.setMinimumSize(BALANCE_TABLE_SIZE);
		jTableBalance.setPreferredSize(BALANCE_TABLE_SIZE);
	}

	private JPanel getJPanelButtons() {
		if (jPanelButtons == null) {
			jPanelButtons = new JPanel();
			jPanelButtons.setLayout(new BoxLayout(jPanelButtons, BoxLayout.Y_AXIS));
			jPanelButtons.add(getJPanelButtonsBill());
			jPanelButtons.add(getJPanelButtonsPayment());
			jPanelButtons.add(Box.createVerticalGlue());
			jPanelButtons.add(getJPanelButtonsActions());
		}
		return jPanelButtons;
	}

	private JPanel getJPanelButtonsBill() {
		if (jPanelButtonsBill == null) {
			jPanelButtonsBill = new JPanel();
			jPanelButtonsBill.setLayout(new BoxLayout(jPanelButtonsBill, BoxLayout.Y_AXIS));
			jPanelButtonsBill.add(getJButtonAddPrescription());
			jPanelButtonsBill.add(getJButtonAddMedical());
			jPanelButtonsBill.add(getJButtonAddOperation());
			jPanelButtonsBill.add(getJButtonAddExam());
			jPanelButtonsBill.add(getJButtonAddOther());
			jPanelButtonsBill.add(getJButtonAddCustom());
            if (GeneralData.ENABLEBILLITEMGROUP)
				jPanelButtonsBill.add(getJButtonAddGroup());
			jPanelButtonsBill.add(getJButtonRemoveItem());
            jPanelButtonsBill.add(getJButtonRemoveAllItem());
			Dimension size = new Dimension(BUTTON_WIDTH, BILL_HEIGHT + TOTAL_HEIGHT);
			jPanelButtonsBill.setMinimumSize(size);
			jPanelButtonsBill.setMaximumSize(size);
			jPanelButtonsBill.setPreferredSize(size);
		}
		return jPanelButtonsBill;
	}

	private JPanel getJPanelButtonsPayment() {
		if (jPanelButtonsPayment == null) {
			jPanelButtonsPayment = new JPanel();
			jPanelButtonsPayment.setLayout(new BoxLayout(jPanelButtonsPayment, BoxLayout.Y_AXIS));
			jPanelButtonsPayment.add(getJButtonAddPayment());
			jPanelButtonsPayment.add(getJButtonHistory());
			jPanelButtonsPayment.add(getJButtonAddRefund());
			if (GeneralData.RECEIPTPRINTER) {
                jPanelButtonsPayment.add(getJButtonPrintBill());
			}
			jPanelButtonsPayment.add(getJButtonRemovePayment());
			Dimension size = new Dimension(BUTTON_WIDTH, PAYMENT_HEIGHT);
			jPanelButtonsPayment.setMinimumSize(size);
			jPanelButtonsPayment.setMaximumSize(size);
		}
		return jPanelButtonsPayment;
	}

	private JPanel getJPanelButtonsActions() {
		if (jPanelButtonsActions == null) {
			jPanelButtonsActions = new JPanel();
			jPanelButtonsActions.setLayout(new BoxLayout(jPanelButtonsActions, BoxLayout.Y_AXIS));
			jPanelButtonsActions.add(getJButtonBalance());
			jPanelButtonsActions.add(getJButtonSave());
			jPanelButtonsActions.add(getJButtonPaid());
			jPanelButtonsActions.add(getJButtonClose());
		}
		return jPanelButtonsActions;
	}

	private JButton getJButtonBalance() {
		if (jButtonBalance == null) {
			jButtonBalance = new JButton(MessageBundle.getMessage("angal.newbill.givechange.btn"));
			jButtonBalance.setMnemonic(MessageBundle.getMnemonic("angal.newbill.givechange.btn.key"));
			jButtonBalance.setMaximumSize(BUTTON_ACTION_SIZE);
			jButtonBalance.setIcon(new ImageIcon("rsc/icons/money_button.png"));
			jButtonBalance.setHorizontalAlignment(SwingConstants.LEFT);
			toggleJButtonBalance();
			jButtonBalance.addActionListener(actionEvent -> {
				Icon icon = new ImageIcon("rsc/icons/money_dialog.png");
				BigDecimal amount = new BigDecimal(0);
				String quantity = (String) JOptionPane.showInputDialog(this, MessageBundle.getMessage("angal.newbill.entercustomercash.txt"),
						MessageBundle.getMessage("angal.newbill.givechange.title"), JOptionPane.OK_CANCEL_OPTION, icon, null, amount);
				if (quantity != null) {
					try {
						amount = new BigDecimal(quantity);
						if (amount.equals(new BigDecimal(0)) || amount.compareTo(balance) < 0) {
							return;
						}
						JOptionPane.showMessageDialog(this,
								MessageBundle.formatMessage("angal.newbill.givechange.fmt.msg", amount.subtract(balance)),
								MessageBundle.getMessage("angal.newbill.givechange.title"), JOptionPane.OK_OPTION, icon);
					} catch (Exception eee) {
						MessageDialog.error(this, "angal.newbill.invalidquantitypleasetryagain.msg");
					}
				}
			});
		}
		return jButtonBalance;
	}

	private void toggleJButtonBalance() {
		if (insert) {
			jButtonBalance.setEnabled(false);
		}
	}

	private JButton getJButtonSave() {
		if (jButtonSave == null) {
			jButtonSave = new JButton(MessageBundle.getMessage("angal.common.save.btn"));
			jButtonSave.setMnemonic(MessageBundle.getMnemonic("angal.common.save.btn.key"));
			jButtonSave.setMaximumSize(BUTTON_ACTION_SIZE);
			jButtonSave.setIcon(new ImageIcon("rsc/icons/save_button.png"));
			jButtonSave.setHorizontalAlignment(SwingConstants.LEFT);
			jButtonSave.addActionListener(actionEvent -> {
				loadDataset();
				checkBill();
				boolean isFullyPaid = balance.doubleValue() == 0;
				if (!checkRefundBeforeSave()) {
					return;
				}
				if (!isFullyPaid) {
					Patient currentPatient = thisBill.getBillPatient();
					if (currentPatient == null || currentPatient.getCode() == 0) {
						MessageDialog.error(this, "angal.newbill.pleaseselectapatient.msg");
						return;
					}

					boolean hasPartner = false;
					boolean hasGuarantor = false;
					boolean partnersEnabled = hasPartner();
					boolean guarantorEnabled = hasBillGuarantor();

					if (partnersEnabled) {
						try {
							PartnerBrowserManager partnerBrowserManager = Context.getApplicationContext().getBean(PartnerBrowserManager.class);
							hasPartner = partnerBrowserManager.patientHasPartners(currentPatient.getCode());
						} catch (OHServiceException e) {
							LOGGER.error("Error checking patient partners for bill save", e);
						}
					}

					if (guarantorEnabled) {
						User guarantor = (User) jComboBoxGuarantor.getSelectedItem();
						hasGuarantor = guarantor != null;
					}

					if (partnersEnabled && guarantorEnabled) {
						if (!hasPartner && !hasGuarantor) {
							MessageDialog.error(this, "angal.newbill.cannot.save.without.partner.or.guarantor.msg");
							return;
						}
					} else if (partnersEnabled) {
						if (!hasPartner) {
							MessageDialog.error(this, "angal.newbill.cannot.save.without.partner.msg");
							return;
						}
					} else if (guarantorEnabled) {
						if (!hasGuarantor) {
							MessageDialog.error(this, "angal.newbill.cannot.save.without.guarantor.msg");
							return;
						}
					}
				}

				if (Objects.equals(wardComboBox.getSelectedItem(), "")) {
					MessageDialog.error(this, "angal.newbill.selectward.msg");
					return;
				}
				if (thisBill.getPriceList() == null) {
					thisBill.setPriceList(lstArray.get(0));
				}
				if (insert) {
					Bill newBill = new Bill(
                        0,
                        thisBill.getDate(),
                        null,
                        true,
                        thisBill.getPriceList(), // List
                        thisBill.getPriceList().getName(), // List name
                        thisBill.isPatient(), // is a Patient?
                        thisBill.getBillPatient(), // Patient
                        thisBill.isPatient() ? thisBill.getBillPatient().getName() : jTextFieldPatient.getText(), // Patient Name
                        paid ? "C" : "O", // CLOSED or OPEN TODO: enumerate bills status
                        total.doubleValue(), // Total
                        balance.doubleValue(),
                        0,// Balance
                        user, // User
                        thisBill.getAdmission(),
                        getMainReductionPlan(),
                        (Ward) wardComboBox.getSelectedItem()
					);

					if (hasBillGuarantor()) {
						User guarantor = (User) jComboBoxGuarantor.getSelectedItem();
						if (balance.doubleValue() != 0 && guarantor == null) {
							boolean hasPartnerForNewBill = false;
							if (hasPartner()) {
								try {
									PartnerBrowserManager partnerBrowserManager = Context.getApplicationContext().getBean(PartnerBrowserManager.class);
									hasPartnerForNewBill = partnerBrowserManager.patientHasPartners(thisBill.getBillPatient().getCode());
								} catch (OHServiceException e) {
									LOGGER.error("Error checking patient partners", e);
								}
							}

							if (!hasPartnerForNewBill) {
								MessageDialog.error(this, "angal.newbill.selectguarantor.msg");
								return;
							}
						} else if (guarantor != null) {
							newBill.setGuarantor(guarantor);
						}
					}
					if (balance.doubleValue() == 0 && !paid) {
						if (GeneralData.ALLOWOPENBILLWITHZEROBALANCE) {
							int result = MessageDialog.yesNo(this, "angal.newbill.billsave.msg");
							newBill.setStatus(result == JOptionPane.YES_OPTION ? "C" : newBill.getStatus());
						} else {
							newBill.setStatus("C");
						}
					}
					try {
						billBrowserManager.newBill(newBill, billItems, payItems);
						thisBill.setId(newBill.getId());
					} catch (OHServiceException ex) {
						OHServiceExceptionUtil.showMessages(ex, this);
						return;
					}
					fireBillInserted(newBill);
					dispose();
				} else {
					Bill updateBill = new Bill(
                        thisBill.getId(), // Bill ID
                        thisBill.getDate(), // from calendar
                        today, // updateDate from most recent payment, will be set later
                        true, // is a PriceList? always true, non-pricelist not managed
                        thisBill.getPriceList(), // List
                        thisBill.getPriceList().getName(), // List name
                        thisBill.isPatient(), // is a Patient?
                        thisBill.getBillPatient(), // Patient
                        thisBill.isPatient() ? thisBill.getPatName() : jTextFieldPatient.getText(), // Patient Name
                        paid || ("C".equals(thisBill.getStatus()) && isFullyPaid) ? "C" : "O", // CLOSED or OPEN
                        total.doubleValue(), // Total
                        balance.doubleValue(), // Balance
						thisBill.getLock(),
                        user, // User
                        thisBill.getAdmission(),
                        getMainReductionPlan(),
                        (Ward) wardComboBox.getSelectedItem()
                    ); // Admission

					if (balance.doubleValue() == 0 && !paid) {
						if (GeneralData.ALLOWOPENBILLWITHZEROBALANCE) {
							int result = MessageDialog.yesNo(this, "angal.newbill.billsave.msg");
							updateBill.setStatus(result == JOptionPane.YES_OPTION ? "C" : updateBill.getStatus());
						} else {
							updateBill.setStatus("C");
						}
					}

                   if (hasBillGuarantor()) {
						User guarantor = (User) jComboBoxGuarantor.getSelectedItem();
						if (balance.doubleValue() != 0 && guarantor == null) {
							boolean hasPartnerForUpdate = false;
							if (hasPartner()) {
								try {
									PartnerBrowserManager partnerBrowserManager = Context.getApplicationContext().getBean(PartnerBrowserManager.class);
									hasPartnerForUpdate = partnerBrowserManager.patientHasPartners(thisBill.getBillPatient().getCode());
								} catch (OHServiceException e) {
									LOGGER.error("Error checking patient partners", e);
								}
							}

							if (!hasPartnerForUpdate) {
								MessageDialog.error(this, "angal.newbill.selectguarantor.msg");
								return;
							}
						} else if (guarantor != null) {
							updateBill.setGuarantor(guarantor);
						}
					}

					try {
						billBrowserManager.updateBill(updateBill, billItems, payItems);
					} catch (OHServiceException ex) {
						OHServiceExceptionUtil.showMessages(ex, this);
						return;
					}
					fireBillInserted(updateBill);
				}
				if (hasNewPayments()) {
					TxtPrinter.initialize();
					new GenericReportBill(thisBill.getId(), GeneralData.PATIENTBILL, false, !TxtPrinter.PRINT_WITHOUT_ASK);
				}
				if (paid && GeneralData.RECEIPTPRINTER) {
					TxtPrinter.initialize();
					if (TxtPrinter.PRINT_AS_PAID) {
						new GenericReportBill(thisBill.getId(), GeneralData.PATIENTBILL, false, !TxtPrinter.PRINT_WITHOUT_ASK);
					}
				}
				RememberDates.setLastBillDate(thisBill.getDate());
				dispose();
			});
		}
		return jButtonSave;
	}

	/** Sum of the payments (positive amounts) of the bill. */
	private BigDecimal getPaidAmount() {
		BigDecimal paidAmount = BigDecimal.ZERO;
		for (BillPayments pay : payItems) {
			if (pay.getAmount() > 0) {
				paidAmount = paidAmount.add(new BigDecimal(Double.toString(pay.getAmount())));
			}
		}
		return paidAmount;
	}

	/** Sum of the refunds (negative payments, as a positive amount) of the bill. */
	private BigDecimal getRefundedAmount() {
		BigDecimal refundedAmount = BigDecimal.ZERO;
		for (BillPayments pay : payItems) {
			if (pay.getAmount() < 0) {
				refundedAmount = refundedAmount.add(new BigDecimal(Double.toString(pay.getAmount())).negate());
			}
		}
		return refundedAmount;
	}

	/**
	 * The amount that must be refunded to the patient: what was paid beyond the bill total
	 * (e.g. the price of the items removed from an already paid bill).
	 */
	private BigDecimal getDueRefund() {
		return getPaidAmount().subtract(bigTotal).max(BigDecimal.ZERO);
	}

	/**
	 * Check that the refunds are exactly what the patient has overpaid (e.g. after removing items from an already
	 * paid bill) and show a message adapted to the situation: nothing refunded yet, partially refunded, or refunded
	 * more than due.
	 *
	 * @return {@code true} if the save can go on
	 */
	private boolean checkRefundBeforeSave() {
		BigDecimal paidAmount = getPaidAmount();
		BigDecimal refundedAmount = getRefundedAmount();
		BigDecimal dueRefund = getDueRefund();
		if (balance.signum() < 0) {
			BigDecimal remainingRefund = balance.negate();
			if (refundedAmount.signum() == 0) {
				MessageDialog.error(this, "angal.newbill.refund.notdone.fmt.msg",
					paidAmount.doubleValue(), bigTotal.doubleValue(), remainingRefund.doubleValue());
			} else {
				MessageDialog.error(this, "angal.newbill.refund.partial.fmt.msg",
					dueRefund.doubleValue(), refundedAmount.doubleValue(), remainingRefund.doubleValue());
			}
			return false;
		}
		BigDecimal excessRefund = refundedAmount.subtract(dueRefund);
		if (excessRefund.signum() > 0) {
			MessageDialog.error(this, "angal.newbill.refund.toomuch.fmt.msg",
				dueRefund.doubleValue(), refundedAmount.doubleValue(), excessRefund.doubleValue());
			return false;
		}
		return true;
	}

	private boolean hasNewPayments() {
		return (insert && !payItems.isEmpty()) || (payItems.size() - payItemsSaved) > 0;
	}

    private JButton getJButtonPrintBill() {
        if (jButtonPrintBill == null) {
            jButtonPrintBill = new JButton(MessageBundle.getMessage("angal.billbrowser.receipt.btn"));
            jButtonPrintBill.setMnemonic(MessageBundle.getMnemonic("angal.billbrowser.receipt.btn.key"));
            jButtonPrintBill.setMaximumSize(BUTTON_PAYMENT_SIZE);
            jButtonPrintBill.setHorizontalAlignment(SwingConstants.LEFT);
            jButtonPrintBill.setIcon(new ImageIcon("rsc/icons/receipt_button.png"));
            jButtonPrintBill.addActionListener(actionEvent -> {
                TxtPrinter.initialize();

                if (thisBill.getStatus().equals("O") && GeneralData.ALLOWPRINTOPENEDBILL) {
                    new GenericReportBill(thisBill.getId(), GeneralData.PATIENTBILL, false, true);
                } else if (thisBill.getStatus().equals("C") ) {
                    new GenericReportBill(thisBill.getId(), GeneralData.PATIENTBILL, false, true);
                } else {
                    MessageDialog.error(this, "angal.billbrowser.thebillisstillopen.msg");
                    return;
                }
            });
        }
        return jButtonPrintBill;
    }

    private void setJButtonPrintBill() {
        if (insert && jButtonPrintBill != null) {
            jButtonPrintBill.setEnabled(false);
        }
    }

	private JButton getJButtonPaid() {
		if (jButtonPaid == null) {
			jButtonPaid = new JButton(MessageBundle.getMessage("angal.newbill.paid.btn"));
			jButtonPaid.setMnemonic(MessageBundle.getMnemonic("angal.newbill.paid.btn.key"));
			jButtonPaid.setMaximumSize(BUTTON_ACTION_SIZE);
			jButtonPaid.setIcon(new ImageIcon("rsc/icons/ok_button.png"));
			jButtonPaid.setHorizontalAlignment(SwingConstants.LEFT);
			toggleJButtonPaid();
			jButtonPaid.addActionListener(actionEvent -> {

				LocalDateTime datePay;

				Icon icon = new ImageIcon("rsc/icons/money_dialog.png"); //$NON-NLS-1$
				int ok = MessageDialog.yesNo(this, icon, "angal.newbill.doyouwanttosetthecurrentbillaspaid.msg");
				if (ok == JOptionPane.NO_OPTION) {
					return;
				}

				if (balance.compareTo(new BigDecimal(0)) > 0) {
					if (thisBill.getDate().isBefore(today)) { // if Bill is in the past the user will be asked for PAID date

						icon = new ImageIcon("rsc/icons/calendar_dialog.png"); //$NON-NLS-1$

						GoodDateTimeSpinnerChooser datePayChooser = new GoodDateTimeSpinnerChooser(TimeTools.getNow());

						int r = JOptionPane.showConfirmDialog(this, datePayChooser,
								MessageBundle.getMessage("angal.newbill.dateofpayment.title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE,
								icon);

						if (r == JOptionPane.OK_OPTION) {
							datePay = datePayChooser.getLocalDateTime();
						} else {
							return;
						}

						if (isValidPaymentDate(datePay)) {
							addPayment(datePay, balance.doubleValue());
						} else {
							return;
						}
					} else {
						datePay = TimeTools.getNow();
						addPayment(datePay, balance.doubleValue());
					}
				}
				paid = true;
				updateBalance();
				jButtonSave.doClick();
			});
		}
		return jButtonPaid;
	}

	private void toggleJButtonPaid() {
		if (insert) {
			jButtonPaid.setEnabled(false);
		}
	}

	private JButton getJButtonClose() {
		if (jButtonClose == null) {
			jButtonClose = new JButton(MessageBundle.getMessage("angal.common.close.btn"));
			jButtonClose.setMnemonic(MessageBundle.getMnemonic("angal.common.close.btn.key"));
			jButtonClose.setMaximumSize(BUTTON_ACTION_SIZE);
			jButtonClose.setIcon(new ImageIcon("rsc/icons/close_button.png"));
			jButtonClose.setHorizontalAlignment(SwingConstants.LEFT);
			jButtonClose.addActionListener(actionEvent -> {
				if (modified) {
					int ok = MessageDialog.yesNoCancel(this, "angal.newbill.billhasbeenchangedwouldyouliketosavethechanges.msg");
					if (ok == JOptionPane.YES_OPTION) {
						jButtonSave.doClick();
					} else if (ok == JOptionPane.NO_OPTION) {
						dispose();
					}
				} else {
					dispose();
				}
			});
		}
		return jButtonClose;
	}

	private JButton getJButtonAddRefund() {
		if (jButtonAddRefund == null) {
			jButtonAddRefund = new JButton(MessageBundle.getMessage("angal.newbill.refund.btn"));
			jButtonAddRefund.setMnemonic(MessageBundle.getMnemonic("angal.newbill.refund.btn.key"));
			jButtonAddRefund.setMaximumSize(BUTTON_PAYMENT_SIZE);
			jButtonAddRefund.setHorizontalAlignment(SwingConstants.LEFT);
			jButtonAddRefund.setIcon(new ImageIcon("rsc/icons/plus_button.png"));
			jButtonAddRefund.addActionListener(actionEvent -> {

				Icon icon = new ImageIcon("rsc/icons/money_dialog.png");
				BigDecimal amount = new BigDecimal(0);

				LocalDateTime datePay;

				String quantity = (String) JOptionPane.showInputDialog(this, MessageBundle.getMessage("angal.newbill.insertquantity.txt"),
						MessageBundle.getMessage("angal.common.quantity.txt"), JOptionPane.PLAIN_MESSAGE, icon, null, amount);
				if (quantity != null) {
					try {
						amount = new BigDecimal(quantity).negate();
						if (amount.equals(new BigDecimal(0))) {
							return;
						}
					} catch (Exception eee) {
						MessageDialog.error(this, "angal.newbill.invalidquantitypleasetryagain.msg");
						return;
					}
					BigDecimal dueRefund = getDueRefund();
					BigDecimal remainingRefund = dueRefund.subtract(getRefundedAmount()).max(BigDecimal.ZERO);
					if (amount.negate().compareTo(remainingRefund) > 0) {
						MessageDialog.error(this, "angal.newbill.refund.morethandue.fmt.msg",
							amount.negate().doubleValue(), remainingRefund.doubleValue());
						return;
					}
				} else {
					return;
				}

				if (thisBill.getDate().isBefore(today)) { // if is a bill in the past the user will be asked for date of payment

					GoodDateTimeSpinnerChooser datePayChooser = new GoodDateTimeSpinnerChooser(TimeTools.getNow());
					int r = JOptionPane.showConfirmDialog(this, datePayChooser, MessageBundle.getMessage("angal.newbill.dateofpayment.title"),
							JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);

					if (r == JOptionPane.OK_OPTION) {
						datePay = datePayChooser.getLocalDateTime();
					} else {
						return;
					}

					if (isValidPaymentDate(datePay)) {
						addPayment(datePay, amount.doubleValue());
					}
				} else {
					datePay = TimeTools.getNow();
					addPayment(datePay, amount.doubleValue());
				}
			});
		}
		return jButtonAddRefund;
	}

	private boolean isValidPaymentDate(LocalDateTime datePay) {
		LocalDateTime now = TimeTools.getNow().withSecond(0).withNano(0);

		LocalDateTime billDate = thisBill.getDate().withSecond(0).withNano(0);
		LocalDateTime paymentDate = datePay.withSecond(0).withNano(0);

		LocalDateTime lastPay = payItems.isEmpty()
				? billDate
				: payItems.get(payItems.size() - 1).getDate().withSecond(0).withNano(0);

		if (paymentDate.isBefore(billDate)) {
			MessageDialog.error(this, "angal.newbill.paymentmadebeforebilldate.msg");
			return false;
		} else if (paymentDate.isBefore(lastPay)) {
			MessageDialog.error(this, "angal.newbill.thedateisbeforethelastpayment.msg");
			return false;
		} else if (paymentDate.isAfter(now)) {
			MessageDialog.error(this, "angal.newbill.payementsinthefuturearenotallowed.msg");
			return false;
		}
		return true;
	}

	private JButton getJButtonAddPayment() {
		if (jButtonAddPayment == null) {
			jButtonAddPayment = new JButton(MessageBundle.getMessage("angal.newbill.payment.btn"));
			jButtonAddPayment.setMnemonic(MessageBundle.getMnemonic("angal.newbill.payment.btn.key"));
			jButtonAddPayment.setMaximumSize(BUTTON_PAYMENT_SIZE);
			jButtonAddPayment.setHorizontalAlignment(SwingConstants.LEFT);
			jButtonAddPayment.setIcon(new ImageIcon("rsc/icons/plus_button.png"));
			jButtonAddPayment.addActionListener(actionEvent -> {

				if (balance.compareTo(BigDecimal.ZERO) == 0) {
					MessageDialog.error(this, "angal.newbill.balance.zero.msg");
					return;
				}

				Icon icon = new ImageIcon("rsc/icons/money_dialog.png");

				BigDecimal defaultAmount = balance;

				String quantity = (String) JOptionPane.showInputDialog(
						this,
						MessageBundle.getMessage("angal.newbill.insertquantity.txt"),
						MessageBundle.getMessage("angal.common.quantity.txt"),
						JOptionPane.PLAIN_MESSAGE,
						icon,
						null,
						defaultAmount.toString()
				);

				if (quantity == null) {
					return;
				}

				BigDecimal amount;
				try {
					amount = new BigDecimal(quantity);
					if (amount.compareTo(BigDecimal.ZERO) <= 0) {
						MessageDialog.error(this, "angal.newbill.amount.greater.than.zero.msg");
						return;
					}
					if (amount.compareTo(balance) > 0) {
						MessageDialog.info(this,
								MessageBundle.formatMessage("angal.newbill.amounttorefund.msg",
										 (amount.intValue() - balance.intValue())));
						amount = balance;
					}
				} catch (Exception e) {
					MessageDialog.error(this, "angal.newbill.invalidquantitypleasetryagain.msg");
					return;
				}

				GoodDateTimeSpinnerChooser datePayChooser =
						new GoodDateTimeSpinnerChooser(TimeTools.getNow());

				int r = JOptionPane.showConfirmDialog(
						this,
						datePayChooser,
						MessageBundle.getMessage("angal.newbill.dateofpayment.title"),
						JOptionPane.OK_CANCEL_OPTION,
						JOptionPane.PLAIN_MESSAGE
				);

				if (r != JOptionPane.OK_OPTION) return;

				LocalDateTime datePay = datePayChooser.getLocalDateTime();

				if (!isValidPaymentDate(datePay)) return;

				addPayment(datePay, amount.doubleValue());
			});
		}
		return jButtonAddPayment;
	}

	private JButton getJButtonHistory() {
		if (jButtonHistory == null) {
			jButtonHistory = new JButton(MessageBundle.getMessage("angal.billbrowser.billhistory"));
			jButtonHistory.setMnemonic(MessageBundle.getMnemonic("angal.billbrowser.billhistory.key"));
			jButtonHistory.setMaximumSize(BUTTON_PAYMENT_SIZE);
			jButtonHistory.setHorizontalAlignment(SwingConstants.LEFT);

			ImageIcon icon = new ImageIcon("rsc/icons/historique.png");
			Image image = icon.getImage();
			int width = 18;
			int height = 18;
			Image resizedImage = image.getScaledInstance(width, height, Image.SCALE_SMOOTH);
			ImageIcon resizedIcon = new ImageIcon(resizedImage);
			jButtonHistory.setIcon(resizedIcon);

			jButtonHistory.addActionListener(actionEvent -> {
				if (thisBill != null && thisBill.getId() > 0) {
					try {
						BillHistory billHistory = new BillHistory(this, thisBill);
						billHistory.setVisible(true);
					} catch (OHServiceException ex) {
						LOGGER.error("Error opening bill history", ex);
						MessageDialog.error(this, "angal.common.error.msg", ex.getMessage());
					}
				} else {
					MessageDialog.info(this, "angal.billbrowser.newinvoicehistorymessage.msg");
				}
			});
		}
		return jButtonHistory;
	}

	private JButton getJButtonRemovePayment() {
		if (jButtonRemovePayment == null) {
			jButtonRemovePayment = new JButton(MessageBundle.getMessage("angal.newbill.removepayment.btn"));
			jButtonRemovePayment.setMnemonic(MessageBundle.getMnemonic("angal.newbill.removepayment.btn.key"));
			jButtonRemovePayment.setMaximumSize(BUTTON_PAYMENT_SIZE);
			jButtonRemovePayment.setHorizontalAlignment(SwingConstants.LEFT);
			jButtonRemovePayment.setIcon(new ImageIcon("rsc/icons/delete_button.png"));
			jButtonRemovePayment.addActionListener(actionEvent -> {
				int row = jTablePayment.getSelectedRow();
				if (row > -1) {
					removePayment(row);
				}
			});
			updateRemovePaymentButtonVisibility();
		}
		return jButtonRemovePayment;
	}

	private boolean isPaymentRemovable() {
		return insert && (thisBill == null || (thisBill.getId() == 0 && !"C".equals(thisBill.getStatus())));
	}

	private void updateRemovePaymentButtonVisibility() {
		if (jButtonRemovePayment != null) {
			jButtonRemovePayment.setVisible(isPaymentRemovable());
		}
	}

	private JButton getJButtonAddOther() {
		if (jButtonAddOther == null) {
			jButtonAddOther = new JButton(MessageBundle.getMessage("angal.newbill.other.btn"));
			jButtonAddOther.setMnemonic(MessageBundle.getMnemonic("angal.newbill.other.btn.key"));
			jButtonAddOther.setMaximumSize(BUTTON_ITEM_SIZE);
			jButtonAddOther.setHorizontalAlignment(SwingConstants.LEFT);
			jButtonAddOther.setIcon(new ImageIcon("rsc/icons/plus_button.png"));
			jButtonAddOther.addActionListener(actionEvent -> {

				boolean isPrice = true;

				Map<Integer, PricesOthers> othersHashMap = new HashMap<>();
				for (PricesOthers other : othPrices) {
					othersHashMap.put(other.getId(), other);
				}

                List<Price> otherPrices = new ArrayList<>();
                for (Price price : prcListArray) {
                    if (price.getGroup().equals("OTH")) {
                        otherPrices.add(price);
                    }
                }

                Icon icon = new ImageIcon("rsc/icons/plus_dialog.png");
                OhTableModel<Price> model = new OhTableModel<>(otherPrices);

                Price oth = BillItemPicker.showPicker(
                        this,
                        MessageBundle.getMessage("angal.newbill.item.title"),
                        model,
                        icon
                );

                oth = applyReduction(oth);

                if (oth != null) {

                    if (othersHashMap.get(Integer.valueOf(oth.getItem())).isUndefined()) {

                        icon = new ImageIcon("rsc/icons/money_dialog.png");

                        String price = (String) JOptionPane.showInputDialog(
                                this,
                                MessageBundle.getMessage("angal.newbill.howmuchisit.txt"),
                                MessageBundle.getMessage("angal.common.undefined.txt"),
                                JOptionPane.PLAIN_MESSAGE,
                                icon,
                                null,
                                "0"
                        );

                        try {
                            if (price == null) return;

                            double amount = Double.parseDouble(price);
                            oth.setPrice(amount);
                            isPrice = false;

                        } catch (Exception eee) {
                            MessageDialog.error(this,
                                    "angal.newbill.invalidpricepleasetryagain.msg");
                            return;
                        }
                    }

                    if (othersHashMap.get(Integer.valueOf(oth.getItem())).isDischarge()) {
                        double amount = oth.getPrice();
                        oth.setPrice(-amount);
                    }

                    if (othersHashMap.get(Integer.valueOf(oth.getItem())).isDaily()) {

                        int qty = 1;
                        icon = new ImageIcon("rsc/icons/calendar_dialog.png");

                        String quantity = (String) JOptionPane.showInputDialog(
                                this,
                                MessageBundle.getMessage("angal.newbill.howmanydays.txt"),
                                MessageBundle.getMessage("angal.newbill.days.title"),
                                JOptionPane.PLAIN_MESSAGE,
                                icon,
                                null,
                                qty
                        );

                        try {
                            if (quantity == null || quantity.isEmpty()) return;

                            qty = Integer.parseInt(quantity);
                            addItem(oth, qty, isPrice);

                        } catch (Exception eee) {
                            MessageDialog.error(this,
                                    "angal.newbill.invalidquantitypleasetryagain.msg");
                        }

                    } else {
                        addItem(oth, 1, isPrice);
                    }
                }
            });
        }
		return jButtonAddOther;
	}

			private JButton getJButtonAddExam() {
				if (jButtonAddExam == null) {
					jButtonAddExam = new JButton(MessageBundle.getMessage("angal.newbill.exam.btn"));
					jButtonAddExam.setMnemonic(MessageBundle.getMnemonic("angal.newbill.exam.btn.key"));
					jButtonAddExam.setMaximumSize(BUTTON_ITEM_SIZE);
					jButtonAddExam.setHorizontalAlignment(SwingConstants.LEFT);
					jButtonAddExam.setIcon(new ImageIcon("rsc/icons/plus_button.png"));
					jButtonAddExam.addActionListener(actionEvent -> {

                List<Price> exams = prcListArray.stream()
                    .filter(p -> "EXA".equals(p.getGroup()))
                    .toList();

                OhTableModel<Price> model = new OhTableModel<>(exams);

                Icon icon = new ImageIcon("rsc/icons/exam_dialog.png");

                Price exam = BillItemPicker.showPicker(
                    this,
                    MessageBundle.getMessage("angal.newbill.exam.title"),
                    model,
                    icon
                );

                exam = applyReduction(exam);

                if (exam != null) {
                    int qty = 1;
                    String quantity = (String) JOptionPane.showInputDialog(this, MessageBundle.getMessage("angal.newbill.insertquantity.txt"),
                            MessageBundle.getMessage("angal.common.quantity.txt"), JOptionPane.PLAIN_MESSAGE, icon, null, qty);

                    try {
                        if (quantity == null || quantity.isEmpty()) {
                            return;
                        }
                        qty = Integer.parseInt(quantity);
                        addItem(exam, qty, true);
                    } catch (Exception eee) {
                        MessageDialog.error(this, "angal.newbill.invalidquantitypleasetryagain.msg");
                    }
                }
			});
		}
		return jButtonAddExam;
	}

	private JButton getJButtonAddOperation() {
		if (jButtonAddOperation == null) {
			jButtonAddOperation = new JButton(MessageBundle.getMessage("angal.newbill.operation.btn"));
			jButtonAddOperation.setMnemonic(MessageBundle.getMnemonic("angal.newbill.operation.btn.key"));
			jButtonAddOperation.setMaximumSize(BUTTON_ITEM_SIZE);
			jButtonAddOperation.setHorizontalAlignment(SwingConstants.LEFT);
			jButtonAddOperation.setIcon(new ImageIcon("rsc/icons/plus_button.png"));
			jButtonAddOperation.addActionListener(actionEvent -> {
                List<Price> operations = prcListArray.stream()
                    .filter(p -> "OPE".equals(p.getGroup()))
                    .toList();

                OhTableModel<Price> model = new OhTableModel<>(operations);

                Icon icon = new ImageIcon("rsc/icons/operation_dialog.png"); //$NON-NLS-1$

                Price operation = BillItemPicker.showPicker(
                    this,
                    MessageBundle.getMessage("angal.newbill.operation.title"),
                    model,
                    icon
                );

                operation = applyReduction(operation);

                if (operation != null) {
                    addItem(operation, 1, true);
                }
			});
		}
		return jButtonAddOperation;
	}

	private JButton getJButtonAddMedical() {
		if (jButtonAddMedical == null) {
			jButtonAddMedical = new JButton(MessageBundle.getMessage("angal.newbill.medical.btn"));
			jButtonAddMedical.setMnemonic(MessageBundle.getMnemonic("angal.newbill.medical.btn"));
			jButtonAddMedical.setMaximumSize(BUTTON_ITEM_SIZE);
			jButtonAddMedical.setHorizontalAlignment(SwingConstants.LEFT);
			jButtonAddMedical.setIcon(new ImageIcon("rsc/icons/plus_button.png"));
            jButtonAddMedical.addActionListener(e -> {

                if (selectedPatient == null) {
                    JOptionPane.showMessageDialog(
                            PatientBillEdit.this,
                            MessageBundle.getMessage("angal.newbill.pleaseselectapatient")
                    );
                    return;
                }

                Ward selectedWard = null;
                String wardCode = "";

                Object selected = wardComboBox.getSelectedItem();
                if (selected instanceof Ward ward) {
                    selectedWard = ward;
                    wardCode = ward.getCode();
                }

                if (wardCode == null || wardCode.isEmpty()) {
                    JOptionPane.showMessageDialog(
                            PatientBillEdit.this,
                            MessageBundle.getMessage("angal.newbill.pleaseselectaward")
                    );
                    return;
                }

                if (selectedWard != null) {
                    try {
                        medWardList = movWardBrowserManager.getMedicalsWard(selectedWard.getCode(), true);
                    } catch (OHServiceException ex) {
                        LOGGER.error("Error retrieving medicals for ward " + selectedWard.getCode(), ex);
                        medWardList = new ArrayList<>();
                    }
                }

                List<Price> medicals = prcListArray.stream()
                        .filter(p -> "MED".equals(p.getGroup()))
                        .toList();

                List<Price> medArray = new ArrayList<>();
                List<MedicalWard> medWardArray = new ArrayList<>();

                for (Price price : medicals) {
                    if (medWardList != null) {
                        for (MedicalWard mw : medWardList) {
                            if (mw != null && mw.getMedical() != null &&
                                    (Objects.equals(price.getItem(), String.valueOf(mw.getMedical().getCode())) ||
                                     Objects.equals(price.getDesc(), mw.getMedical().getDescription()))) {
                                medArray.add(price);
                                medWardArray.add(mw);
                                break;
                            }
                        }
                    }
                }

                if (medArray.isEmpty()) {
                    MessageDialog.warning(
                            PatientBillEdit.this,
                            MessageBundle.getMessage("angal.newbill.stocknotavailableforitem")
                    );
                    return;
                }

                Icon icon = new ImageIcon("rsc/icons/medical_dialog.png");

                OhTableModel<Price> model = new OhTableModel<>(medArray, true);

                Price medical = BillItemPicker.showPicker(
                    this,
                    MessageBundle.getMessage("angal.newbill.medical.title"),
                    model,
                    icon
                );

                if (medical == null) return;

                if (GeneralData.STOCKMVTONBILLSAVE) {

                    final String medicalDesc = medical.getDesc();

                    boolean foundInWard = medWardArray.stream()
                            .anyMatch(mw -> mw.getMedical().getDescription().equals(medicalDesc));
                    if (!foundInWard) {
                        JOptionPane.showMessageDialog(
                                PatientBillEdit.this,
                                MessageBundle.getMessage("angal.newbill.stocknotavailableforitem")
                        );
                        return;
                    }
                }

                medical = applyReduction(medical);

                Integer qty = askMedicalQuantity(medical, null, icon);
                if (qty == null) return;

                BillItems addedItem = addItem(medical, qty, true);
                if (addedItem != null) {
                    MedicalWard mw = getMedicalWard(medical);
                    if (mw != null && mw.getMedical() != null) {
                        addedItem.setItemDisplayCode(mw.getMedical().getProdCode());
                    }
                }
            });
		}
		return jButtonAddMedical;
	}

    private JButton getJButtonAddGroup() {
        if (JButtonAddGroup == null) {
            JButtonAddGroup = new JButton();
            JButtonAddGroup.setText(MessageBundle.getMessage("angal.newbill.additemgroup.btn"));
            JButtonAddGroup.setMnemonic(MessageBundle.getMnemonic("angal.newbill.additemgroup.btn.key"));
            JButtonAddGroup.setMaximumSize(BUTTON_ITEM_SIZE);
            JButtonAddGroup.setHorizontalAlignment(SwingConstants.LEFT);
            JButtonAddGroup.setIcon(new ImageIcon("rsc/icons/plus_button.png"));

            JButtonAddGroup.addActionListener(e -> {
                BillItemGroupBrowser billItemGroupBrowser = new BillItemGroupBrowser(this, true);
                billItemGroupBrowser.addListener(this);
                billItemGroupBrowser.setVisible(true);
            });
        }

        return JButtonAddGroup;
    }

    private JComboBox<Object> getWardComboBox() {
        WardBrowserManager wardBrowserManager = Context.getApplicationContext().getBean(WardBrowserManager.class);
        MovWardBrowserManager manager = Context.getApplicationContext().getBean(MovWardBrowserManager.class);
        Ward ward;

        try {
            ward = thisBill.getAdmission() != null ? thisBill.getAdmission().getWard() : findDefaultWardInNewBill();
        } catch (OHServiceException e) {
            throw new RuntimeException(e);
        }

        if (wardComboBox == null) {
            wardComboBox = new JComboBox<Object>();
            wardComboBox.setPreferredSize(new Dimension(130, 25));

            if (!insert && this.thisBill.getWard() != null) {
                ward = this.thisBill.getWard();
            }

            try {
                if (ward != null && ward.getCode() != null) {
                    medWardList = manager.getMedicalsWard(ward.getCode(), true);
                } else {
                    medWardList = new ArrayList<>();
                }
            } catch (OHServiceException e) {
                LOGGER.error("Error retrieving medicals for ward", e);
                medWardList = new ArrayList<>();
            }

            List<Ward> wardList = null;
            try {
                wardList = wardBrowserManager.getWards();
            } catch (OHServiceException e) {
                throw new RuntimeException(e);
            }

            wardComboBox.addItem("");

            for (Ward elem : wardList) {
                if (elem.isPharmacy())
                    wardComboBox.addItem(elem);

                if (thisBill.getWard() != null && this.thisBill.getWard().getCode().equals(elem.getCode()))
                    wardComboBox.setSelectedItem(elem);
            }

            wardComboBox.setEnabled(true);
            if (!insert && ward != null && !ward.getCode().trim().isEmpty()) {
                wardComboBox.setEnabled(false);
            }

            wardComboBox.addItemListener(new ItemListener() {
                @Override
                public void itemStateChanged(ItemEvent e) {
                    if (e.getStateChange() == ItemEvent.SELECTED) {
                        Object item = e.getItem();
                        if (item instanceof Ward w) {
                            try {
                                medWardList = manager.getMedicalsWard(w.getCode(), true);
                            } catch (OHServiceException ex) {
                                LOGGER.error("Error retrieving medicals for ward", ex);
                                medWardList = new ArrayList<>();
                            }
                        } else {
                            medWardList = new ArrayList<>();
                        }
                    }
                }
            });

            if (ward != null) {
                wardComboBox.setSelectedItem(ward);
            }
        }
        return wardComboBox;
    }

	private Ward findDefaultWardInNewBill() throws OHServiceException {
		WardBrowserManager wardBrowserManager = Context.getApplicationContext().getBean(WardBrowserManager.class);
		String defaultCode = GeneralData.DEFAULTWARDINNEWBILL;
		if (defaultCode != null && !defaultCode.trim().isEmpty()) {
			Ward defaultWard = wardBrowserManager.findWard(defaultCode.trim());
			if (defaultWard != null && defaultWard.isPharmacy()) {
				return defaultWard;
			}
		}
		return wardBrowserManager.findWard("OPD");
	}

	private JButton getJButtonAddCustom() {
		if (jButtonCustom == null) {
			jButtonCustom = new JButton(MessageBundle.getMessage("angal.newbill.custom.btn"));
			jButtonCustom.setMnemonic(MessageBundle.getMnemonic("angal.newbill.custom.btn.key"));
			jButtonCustom.setMaximumSize(BUTTON_ITEM_SIZE);
			jButtonCustom.setHorizontalAlignment(SwingConstants.LEFT);
			jButtonCustom.setIcon(new ImageIcon("rsc/icons/plus_button.png"));
			jButtonCustom.addActionListener(actionEvent -> {
				double amount;
                int qty = 1;
				Icon icon = new ImageIcon("rsc/icons/custom_dialog.png"); //$NON-NLS-1$
				String desc = (String) JOptionPane.showInputDialog(this, MessageBundle.getMessage("angal.newbill.chooseadescription.txt"),
								MessageBundle.getMessage("angal.newbill.customitem.title"), JOptionPane.PLAIN_MESSAGE, icon, null,
								MessageBundle.getMessage("angal.newbill.newdescription.txt"));
				if (desc == null || desc.equals("")) { //$NON-NLS-1$
					return;
				} else {
                    String quantity = (String) JOptionPane.showInputDialog(
                            this,
                            MessageBundle.getMessage("angal.newbill.insertquantity.txt"),
                            MessageBundle.getMessage("angal.common.quantity.txt"),
                            JOptionPane.PLAIN_MESSAGE,
                            icon,
                            null,
                            qty
                    );

					icon = new ImageIcon("rsc/icons/money_dialog.png"); //$NON-NLS-1$
					String price = (String) JOptionPane.showInputDialog(this, MessageBundle.getMessage("angal.newbill.howmuchisit.txt"),
									MessageBundle.getMessage("angal.newbill.customitem.title"), JOptionPane.PLAIN_MESSAGE, icon, null, "0");

                    //$NON-NLS-2$
					try {
                        qty = Integer.parseInt(quantity);
						amount = Double.parseDouble(price);
					} catch (Exception eee) {
						MessageDialog.error(this, "angal.newbill.invalidpricepleasetryagain.msg");
						return;
					}
				}

				try {
					BillItems newItem = new BillItems(0, billBrowserManager.getBill(thisBill.getId()), false, "", //$NON-NLS-1$
									desc, amount, qty);
					addItem(newItem);
				} catch (OHServiceException ohServiceException) {
					MessageDialog.showExceptions(ohServiceException);
				}
			});
		}
		return jButtonCustom;
	}

	private JButton getJButtonRemoveItem() {
		if (jButtonRemoveItem == null) {
			jButtonRemoveItem = new JButton(MessageBundle.getMessage("angal.newbill.removeitem.btn"));
			jButtonRemoveItem.setMnemonic(MessageBundle.getMnemonic("angal.newbill.removeitem.btn.key"));
			jButtonRemoveItem.setMaximumSize(BUTTON_ITEM_SIZE);
			jButtonRemoveItem.setHorizontalAlignment(SwingConstants.LEFT);
			jButtonRemoveItem.setIcon(new ImageIcon("rsc/icons/delete_button.png"));
			jButtonRemoveItem.addActionListener(actionEvent -> {
				int row = jTableBill.getSelectedRow();
				if (row > -1) {
					removeItem(row);
				}
			});
		}
		return jButtonRemoveItem;
	}

    private JButton getJButtonRemoveAllItem() {
        if (jButtonRemoveAllItem == null) {
            jButtonRemoveAllItem = new JButton(MessageBundle.getMessage("angal.newbill.removeallitem.btn"));
            jButtonRemoveAllItem.setMnemonic(MessageBundle.getMnemonic("angal.newbill.removeallitem.btn.key"));
            jButtonRemoveAllItem.setMaximumSize(BUTTON_ITEM_SIZE);
            jButtonRemoveAllItem.setHorizontalAlignment(SwingConstants.LEFT);
            jButtonRemoveAllItem.setIcon(new ImageIcon("rsc/icons/delete_button.png"));
            jButtonRemoveAllItem.addActionListener(actionEvent -> {
                if (billItems.isEmpty()) {
                    return;
                }

                int confirm = JOptionPane.showConfirmDialog(
                        this,
                        MessageBundle.getMessage("angal.newbill.removeallitems.msg"),
                        MessageBundle.getMessage("angal.newbill.confirm.msg"),
                        JOptionPane.YES_NO_OPTION
                );

                if (confirm != JOptionPane.YES_OPTION) {
                    return;
                }

                billItems.clear();
                modified = true;
                updateTotals();
                updateGUI();
            });
        }

        return jButtonRemoveAllItem;
    }

	private void loadFields() {

        if (selectedBillItem != null) {
            searchTextField.setText(selectedBillItem.getItemDisplayCode());
            descriptionTextField.setText(selectedBillItem.getItemDescription());
            quantityTextField.setText(String.valueOf(selectedBillItem.getItemQuantity()));
            priceTextField.setText(String.valueOf(selectedBillItem.getItemAmount()));
            quantityTextField.grabFocus();
            priceTextField.setEnabled(false);

            quantityTextField.grabFocus();
        } else {
            searchTextField.setText("");
            descriptionTextField.setText("");
            quantityTextField.setText("");
            searchTextField.setText("");
            searchTextField.setEnabled(true);
            searchTextField.grabFocus();

            quantityTextField.setEnabled(true);

        }
    }

	private BillItems addItem(Price prc, int qty, boolean isPrice) {
        BillItems item = null;
        if (prc != null) {
			double amount = getVariablePriceAmount(prc, prc.getPrice());
			try {
                item = new BillItems(0, billBrowserManager.getBill(thisBill.getId()), isPrice, prc.getGroup() + prc.getItem(), prc.getDesc(), amount, qty);
				item.setItemGroup(prc.getGroup());
                item.setItemId(prc.getItem());
				item.setPriceID(prc.getItem());
				item.setItemId(prc.getItem());
				if (isPrice) {
					Price originalPrice = getPrice(prc.getItem(), prc.getGroup());
					item.setItemAmountBrut(originalPrice != null && originalPrice.getPrice() != null
							? originalPrice.getPrice()
							: amount);
				}
				billItems.add(item);
                modified = true;
                updateTotals();
                updateGUI();

                return item;
			} catch (OHServiceException e) {
				OHServiceExceptionUtil.showMessages(e, this);
			}

		}

        return  item;
	}

	private void updateTotal() { // only positive items make the bill's total
		total = new BigDecimal(0);
		for (BillItems item : billItems) {
			double amount = item.getItemAmount();
			if (amount > 0) {
				BigDecimal itemAmount = new BigDecimal(Double.toString(amount));
				total = total.add(itemAmount.multiply(new BigDecimal(item.getItemQuantity())));
			}
		}
	}

	private void updateBigTotal() { // the big total (to pay) is made by all items
		bigTotal = new BigDecimal(0);
		for (BillItems item : billItems) {
			BigDecimal itemAmount = new BigDecimal(Double.toString(item.getItemAmount()));
			bigTotal = bigTotal.add(itemAmount.multiply(new BigDecimal(item.getItemQuantity())));
		}
	}

	private void updateBalance() { // the balance is what remaining after payments
		balance = new BigDecimal(0);
		BigDecimal payments = new BigDecimal(0);
		for (BillPayments pay : payItems) {
			BigDecimal payAmount = new BigDecimal(Double.toString(pay.getAmount()));
			payments = payments.add(payAmount);
		}
		balance = bigTotal.subtract(payments);
		if (jButtonPaid != null) {
			jButtonPaid.setEnabled(balance.compareTo(new BigDecimal(0)) >= 0);
		}
		if (jButtonBalance != null) {
			jButtonBalance.setEnabled(balance.compareTo(new BigDecimal(0)) >= 0);
		}
	}

	private void updateTotals() {
		updateTotal();
		updateBigTotal();
		updateBalance();
	}

	private void addItem(BillItems item) {
		if (item != null) {
			billItems.add(item);
			modified = true;
			updateTotals();
			updateGUI();
		}
	}

	private void addPayment(LocalDateTime datePay, double qty) {
		if (qty != 0) {
			try {
				BillPayments pay = new BillPayments(0, billBrowserManager.getBill(thisBill.getId()), datePay, qty, user);
				payItems.add(pay);
			} catch (OHServiceException e) {
				OHServiceExceptionUtil.showMessages(e, this);
			}
			modified = true;
			Collections.sort(payItems);
			updateBalance();
			updateGUI();
		}
	}

	private void removeItem(int row) {
		if (row != -1) {
			billItems.remove(row);
            selectedBillItem = null;
			modified = true;
			updateTotals();
			updateGUI();
		} else {
			MessageDialog.error(null, "angal.newbill.youcannotdeletealreadysaveditems.msg");
		}
	}

	private JButton getJButtonAddPrescription() {
        if (jButtonAddPrescription == null) {
            jButtonAddPrescription = new JButton(MessageBundle.getMessage("angal.newbill.prescription.btn"));
            jButtonAddPrescription.setMaximumSize(BUTTON_ITEM_SIZE);
            jButtonAddPrescription.setHorizontalAlignment(SwingConstants.LEFT);
            jButtonAddPrescription.setIcon(new ImageIcon("rsc/icons/plus_button.png"));
            jButtonAddPrescription.addActionListener(actionEvent -> {

                if (thisBill.getBillPatient() == null || thisBill.getBillPatient().getCode() == 0) {
                    MessageDialog.error(this, "angal.patvac.pleaseselectapatient.msg");
                    return;
                }

                try {
                    if (!billBrowserManager.hasPrescription(thisBill.getBillPatient().getCode())) {
                        MessageDialog.info(this, "angal.newbill.noprescriptionforthispatient.msg");
                        return;
                    }
                } catch (OHServiceException e) {
                    MessageDialog.showExceptions(e);
                    return;
                }

                try {
                    SelectPrescriptions selectPrescriptions = new SelectPrescriptions(this, thisBill.getBillPatient());
                    selectPrescriptions.addPrescriptionSelectedListener(prescriptions -> {
						List<String> alreadyPaidItems = new ArrayList<>();
                        for (BillItems item : prescriptions) {
							boolean alreadyPaid = false;
							try {
								alreadyPaid = billBrowserManager.isPrescriptionAlreadyBilledAndPaid(
										thisBill.getBillPatient().getCode(),
										item.getPrescriptionId(),
										item.getItemGroup()
								);
							} catch (OHServiceException ex) {
							}

							if (alreadyPaid) {
								alreadyPaidItems.add(item.getItemDescription());
								continue;
							}

							boolean itemExists = billItems.stream().anyMatch(bi ->
									bi.getPrescriptionId() != null
											&& bi.getPrescriptionId().equals(item.getPrescriptionId())
											&& bi.getItemGroup() != null
											&& bi.getItemGroup().equals(item.getItemGroup())
							);

							if (!itemExists) {
								try {
									Price price = getPrice(item.getPriceID());

									if (price == null) {
										MessageDialog.warning(PatientBillEdit.this,
												MessageBundle.formatMessage("angal.newbill.pricenotfoundforitem",
														item.getItemDescription()));
										continue;
									}

                                    if ("MED".equals(item.getItemGroup())) {

                                        MedicalWard medicalWard = getMedicalWard(price);

                                        if (medicalWard == null) {

                                            MessageDialog.error(
                                                    PatientBillEdit.this,
                                                    MessageBundle.getMessage("angal.newbill.stocknotavailableforitem")
                                                            + ": " + item.getItemDescription()
                                            );

                                            continue;
                                        }

                                        BillItems validatedItem =
                                                addMedical(medicalWard, item.getItemQuantity());

                                        if (validatedItem != null) {

                                            validatedItem.setPrescriptionId(item.getPrescriptionId());

                                            validatedItem.setItemAmount(item.getItemAmount());

                                            validatedItem.setItemAmountBrut(item.getItemAmountBrut());

                                            validatedItem.setPrice(true);

                                            validatedItem.setItemGroup(item.getItemGroup());

                                            validatedItem.setItemDisplayCode(
                                                    medicalWard.getMedical().getProdCode()
                                            );

                                            modified = true;
                                        }

                                    } else {

                                        BillItems validatedItem = buildBillItem(
                                                price,
                                                item.getItemQuantity(),
                                                item.getItemDescription()
                                        );

                                        if (validatedItem != null) {

                                            validatedItem.setPrescriptionId(item.getPrescriptionId());

                                            validatedItem.setItemGroup(item.getItemGroup());

                                            validatedItem.setItemAmount(item.getItemAmount());

                                            validatedItem.setItemAmountBrut(item.getItemAmountBrut());

                                            validatedItem.setPrice(true);

                                            billItems.add(validatedItem);

                                            modified = true;
                                        }
                                    }
								} catch (OHServiceException ex) {
									MessageDialog.error(PatientBillEdit.this, ex.getMessage());
								}
							} else {
								MessageDialog.warning(PatientBillEdit.this,
										MessageBundle.formatMessage("angal.newbill.prescriptionalreadyadded.fmt.msg",
												item.getItemDescription()));
							}
                        }

						if (!alreadyPaidItems.isEmpty()) {
							MessageDialog.warning(PatientBillEdit.this,
									MessageBundle.formatMessage(
											"angal.newbill.prescriptionsalreadypaid.fmt.msg",
											String.join(", ", alreadyPaidItems)));
						}

						updatePrescriptionButtonVisibility();
                        updateTotals();
                        updateGUI();
                    });
                    selectPrescriptions.setVisible(true);
                } catch (Exception ex) {
                    MessageDialog.error(this, MessageBundle.getMessage("angal.common.error.msg"));
                    LOGGER.error("Error creating SelectPrescriptions", ex);
                }
            });
            jButtonAddPrescription.setVisible(false);
        }
        return jButtonAddPrescription;
    }

    private void updatePrescriptionButtonVisibility() {
        if (jButtonAddPrescription != null) {
            if (thisBill.getBillPatient() != null && thisBill.getBillPatient().getCode() != 0) {
                try {
                    boolean hasPrescriptions = billBrowserManager.hasPrescription(thisBill.getBillPatient().getCode());
                    jButtonAddPrescription.setVisible(hasPrescriptions);
                } catch (OHServiceException e) {
                    jButtonAddPrescription.setVisible(false);
                }
            } else {
                jButtonAddPrescription.setVisible(false);
            }
        }
    }

    private BillItems addOtherPrice(Price oth, int qty) {
        if (qty <= 0) {
            qty = 1;
        }

        try {
            BillItems billItem = buildBillItem(oth, qty, oth.getDesc());
            if (billItem != null) {
				billItem.setItemGroup(oth.getGroup());
                billItems.add(billItem);
                modified = true;
                updateTotals();
                updateGUI();
                return billItem;
            }
        } catch (OHServiceException ex) {
            MessageDialog.error(this, ex.getMessage());
        }

        return null;
    }

    private BillItems addExamAndOperation(Price price) {
        try {
            BillItems billItem = buildBillItem(price, 1, price.getDesc());
            if (billItem != null) {
                billItems.add(billItem);
                modified = true;
                updateTotals();
                updateGUI();
                return billItem;
            }
        } catch (OHServiceException ex) {
            MessageDialog.error(this, ex.getMessage());
        }

        return null;
    }

    private BillItems addMedical(MedicalWard med, int qty) {
        Price price = getPrice(med);

        if (price != null) {
            try {
                BillItems billItem = buildBillItem(price, qty, price.getDesc());
                if (billItem != null) {
                    billItems.add(billItem);
                    modified = true;
                    updateTotals();
                    updateGUI();
                    return billItem;
                }
            } catch (OHServiceException ex) {
                if (ex.getMessage().contains("qtynotinstock")) {
                    JOptionPane.showMessageDialog(PatientBillEdit.this,
                            MessageBundle.getMessage("angal.newbill.qtynotinstock"),
                            MessageBundle.getMessage("angal.newbill.invalidquantity"),
                            JOptionPane.ERROR_MESSAGE);
                } else {
                    MessageDialog.error(this, ex.getMessage());
                }
            }
        }

        return null;
    }

    private Price getPrice(MedicalWard med) {

       if (med != null) {
           for (Price price : prcListArray) {
               if (price != null
                       && "MED".equals(price.getGroup())
                       && Objects.equals(price.getItem(), String.valueOf(med.getMedical().getCode()))) {
                   return price;
               }
           }
       }
        return null;
    }

    private Price getPrice(String itemCode, String group) {

        for (Price price : prcListArray) {
            if (price.getGroup().equals(group)) {
                if (price.getItem().equals(itemCode)) {
                    return price;
                }
            }
        }
        return null;
    }

    private Price getPrice(PricesOthers oth) {

        for (Price price : prcListArray) {
            if (price.getGroup().equals("OTH")) {
                if (price.getItem().equals(String.valueOf(oth.getId()))) {
                    return price;
                }
            }
        }
        return null;
    }

    private MedicalWard getMedicalWard(Price price) {
        if (price == null) {
            return null;
        }

        if ("MED".equals(price.getGroup()) && GeneralData.STOCKMVTONBILLSAVE && medWardList != null && medWardList.isEmpty()) {
            JOptionPane.showMessageDialog(
                    PatientBillEdit.this,
                    MessageBundle.getMessage("angal.newbill.stocknotavailableforitem") + (price != null ? price.getDesc() : "")
            );
            return null;
        }

        if (medWardList == null || medWardList.isEmpty()) {
            return null;
        }
        
        for (MedicalWard medicalWard : medWardList) {
            if (medicalWard != null && medicalWard.getMedical() != null &&
                (Objects.equals(price.getItem(), String.valueOf(medicalWard.getMedical().getCode())) ||
                 (medicalWard.getMedical().getDescription() != null && medicalWard.getMedical().getDescription().equals(price.getDesc())))) {
                return medicalWard;
            }
        }

        return null;
    }

    private boolean containPrice(Price price, double qty) {
        if (price == null || medWardList == null || medWardList.isEmpty()) return false;

        for (MedicalWard medicalWard : medWardList) {
            if (medicalWard == null || medicalWard.getMedical() == null || medicalWard.getMedical().getDescription() == null) {
                continue;
            }
            String desc = medicalWard.getMedical().getDescription();
            try {
                if ((desc.equals(price.getDesc()) || Objects.equals(price.getItem(), String.valueOf(medicalWard.getMedical().getCode()))) && movWardBrowserManager.getTotalWardQuantity(medicalWard.getId().getWard().getCode(), medicalWard.getId().getMedical().getCode()) >= qty) {
                    return true;
                }
            } catch (OHServiceException e) {
                throw new RuntimeException(e);
            }
        }
        return false;
    }

    private String formatQuantity(double qty) {
        if (qty == (long) qty) {
            return String.format("%d", (long) qty);
        } else {
            return String.format(Locale.ROOT, "%.2f", qty);
        }
    }

    private Integer askMedicalQuantity(Price price, MedicalWard medWard, Icon icon) {
        Medical medical = null;
        if (medWard != null && medWard.getMedical() != null) {
            medical = medWard.getMedical();
        } else if (medWardList != null && price != null) {
            for (MedicalWard mw : medWardList) {
                if (mw != null && mw.getMedical() != null &&
                        (Objects.equals(price.getItem(), String.valueOf(mw.getMedical().getCode())) ||
                         (price.getDesc() != null && price.getDesc().equals(mw.getMedical().getDescription())))) {
                    medical = mw.getMedical();
                    if (medWard == null) {
                        medWard = mw;
                    }
                    break;
                }
            }
        }

        if (price != null && price.getItem() != null) {
            try {
                int medCode = Integer.parseInt(price.getItem());
                Medical freshMed = medicalBrowsingManager.getMedical(medCode);
                if (freshMed != null) {
                    medical = freshMed;
                }
            } catch (Exception ignored) {
            }
        }

        Ward ward = null;
        if (wardComboBox != null) {
            Object selected = wardComboBox.getSelectedItem();
            if (selected instanceof Ward w) {
                ward = w;
            }
        }

        double wardQty = 0.0;
        if (ward != null && medical != null) {
            try {
                wardQty = movWardBrowserManager.getTotalWardQuantity(ward.getCode(), medical.getCode());
            } catch (OHServiceException e) {
                LOGGER.error("Error retrieving total ward quantity", e);
                if (medWard != null) {
                    wardQty = medWard.getQty();
                }
            }
        } else if (medWard != null) {
            wardQty = medWard.getQty();
        }

        int alreadyBilledQty = 0;
        if (billItems != null && price != null) {
            for (BillItems bi : billItems) {
                if (bi == null) continue;
                boolean matchCode = Objects.equals(bi.getPriceID(), price.getItem()) ||
                        (medical != null && Objects.equals(bi.getItemDisplayCode(), medical.getProdCode()));
                boolean matchDesc = bi.getItemDescription() != null && bi.getItemDescription().equals(price.getDesc());
                if (matchCode || matchDesc) {
                    alreadyBilledQty += bi.getItemQuantity();
                }
            }
        }

        double availableInWard = Math.max(0.0, wardQty - alreadyBilledQty);
        double centralStockQty = (medical != null) ? medical.getTotalQuantity() : 0.0;

        JPanel msgPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(2, 2, 4, 2);

        String desc = (medical != null && medical.getDescription() != null) ? medical.getDescription() : (price != null ? price.getDesc() : "");
        String prodCode = (medical != null && medical.getProdCode() != null) ? medical.getProdCode() : "";
        String descText = (prodCode != null && !prodCode.isEmpty()) ? desc + " (" + prodCode + ")" : desc;

        JLabel lblDesc = new JLabel(descText);
        lblDesc.setFont(lblDesc.getFont().deriveFont(Font.BOLD, 13f));
        msgPanel.add(lblDesc, gbc);

        gbc.gridy++;
        String wardQtyStr = formatQuantity(availableInWard);
        String wardLabelText;
        if (ward != null && ward.getDescription() != null && !ward.getDescription().isEmpty()) {
            wardLabelText = MessageBundle.formatMessage("angal.newbill.availableinward.fmt.msg", ward.getDescription(), wardQtyStr);
        } else {
            wardLabelText = MessageBundle.formatMessage("angal.newbill.availableinwardgeneral.fmt.msg", wardQtyStr);
        }
        JLabel lblWard = new JLabel(wardLabelText);
        lblWard.setFont(lblWard.getFont().deriveFont(Font.BOLD));
        lblWard.setForeground(availableInWard > 0 ? new Color(0, 120, 0) : Color.RED);
        msgPanel.add(lblWard, gbc);

        gbc.gridy++;
        String stockQtyStr = formatQuantity(centralStockQty);
        JLabel lblStock = new JLabel(MessageBundle.formatMessage("angal.newbill.totalstock.fmt.msg", stockQtyStr));
        msgPanel.add(lblStock, gbc);

        gbc.gridy++;
        gbc.insets = new Insets(8, 2, 2, 2);
        JLabel lblPrompt = new JLabel(MessageBundle.getMessage("angal.newbill.insertquantity.txt"));
        msgPanel.add(lblPrompt, gbc);

        String quantityStr = (String) JOptionPane.showInputDialog(
                this,
                msgPanel,
                MessageBundle.getMessage("angal.common.quantity.txt"),
                JOptionPane.PLAIN_MESSAGE,
                icon,
                null,
                1
        );

        if (quantityStr == null || quantityStr.trim().isEmpty()) {
            return null;
        }

        int qty;
        try {
            qty = Integer.parseInt(quantityStr.trim());
            if (qty <= 0) {
                MessageDialog.error(this, "angal.newbill.invalidquantitypleasetryagain.msg");
                return null;
            }
        } catch (NumberFormatException e) {
            MessageDialog.error(this, "angal.newbill.invalidquantitypleasetryagain.msg");
            return null;
        }

        if (GeneralData.STOCKMVTONBILLSAVE && qty > availableInWard) {
            MessageDialog.error(this, "angal.newbill.qtynotinstock");
            return null;
        }

        return qty;
    }

    private void searchItem() {

        String searchValue = searchTextField.getText();

        if (selectedPatient == null) {
            JOptionPane.showMessageDialog(
                PatientBillEdit.this,
                MessageBundle.getMessage("angal.newbill.pleaseselectapatient")
            );
            return;
        }

        boolean stockMove = GeneralData.STOCKMVTONBILLSAVE;

        // Ward selection
        Ward selectedWard = null;
        String wardCode = "";

        Object selected = wardComboBox.getSelectedItem();

        if (selected instanceof Ward) {
            selectedWard = (Ward) selected;
            wardCode = selectedWard.getCode();
        }

        if ((wardCode == null || wardCode.isEmpty()) && stockMove) {
            JOptionPane.showMessageDialog(
                    PatientBillEdit.this,
                    MessageBundle.getMessage("angal.newbill.pleaseselectaward")
            );
            return;
        }

        List<Object> itemArray = new ArrayList<>();

        if (selectedWard != null) {
            try {
                medWardList = movWardBrowserManager.getMedicalsWard(selectedWard.getCode(), true);
            } catch (OHServiceException ex) {
                LOGGER.error("Error retrieving medicals for ward " + selectedWard.getCode(), ex);
                medWardList = new ArrayList<>();
            }
        }

        try {
            othPrices = pricesOthersManager.getOthers();
        } catch (OHServiceException e) {
            LOGGER.error("Error retrieving others prices", e);
        }

        for (Price price : prcListArray) {
            if (!price.getGroup().equals("MED")) {
                if (price.getGroup().equals("OTH")) {
                    PricesOthers pricesOther = null;
                    if (othPrices != null) {
                        pricesOther = othPrices.stream()
                                .filter(p -> p.getId() == Integer.parseInt(price.getItem()))
                                .findFirst()
                                .orElse(null);
                    }
                    if (pricesOther != null) {
                        itemArray.add(pricesOther);
                    } else {
                        itemArray.add(price);
                    }
                } else {
                    itemArray.add(price);
                }
            } else {
                if (selectedWard != null) {
                    if (medWardList != null) {
                        for (MedicalWard mw : medWardList) {
                            if (mw != null && mw.getMedical() != null &&
                                    (Objects.equals(price.getItem(), String.valueOf(mw.getMedical().getCode())) ||
                                     Objects.equals(price.getDesc(), mw.getMedical().getDescription()))) {
                                itemArray.add(price);
                                break;
                            }
                        }
                    }
                } else {
                    itemArray.add(price);
                }
            }
        }

        if (itemArray.isEmpty()) {
            return;
        }

        OhTableModel<Object> modelOh = new OhTableModel<>(itemArray, true);

        Object selectedItem = null;
        try {
            selectedItem = modelOh.filter(searchValue);
        } catch (OHException e) {
            throw new RuntimeException(e);
        }

        if (selectedItem == null) {

           selectedItem = BillItemPicker.showPicker(
                    this,
                    MessageBundle.getMessage("angal.newbill.item.title"),
                    modelOh,
                    new ImageIcon("rsc/icons/plus_button.png")
            );
        }

        if (selectedItem == null) {
            return;
        }

        Price price = null;
        MedicalWard med = null;

        int qty = 1;
        BillItems billItem = null;

        if (selectedItem instanceof MedicalWard) {
            med = (MedicalWard) selectedItem;
            price = getPrice(med);

            if (price == null) {
                return;
            }

            Integer inputQty = askMedicalQuantity(price, med, new ImageIcon("rsc/icons/plus_button.png"));
            if (inputQty == null) {
                return;
            }
            qty = inputQty;

            try {
                billItem = buildBillItem(price, qty, price.getDesc());
                if (billItem != null) {
                    billItem.setItemDisplayCode(med.getMedical().getProdCode());
                }
            } catch (Exception eee) {
                MessageDialog.error(this, "angal.newbill.invalidquantitypleasetryagain.msg");
            }

        } else if (selectedItem instanceof Price) {

            price = (Price) selectedItem;

            if (price.getGroup().equals("MED")) {

                med = getMedicalWard(price);

                if (med != null) {
                    Integer inputQty = askMedicalQuantity(price, med, new ImageIcon("rsc/icons/plus_button.png"));
                    if (inputQty == null) {
                        return;
                    }
                    qty = inputQty;

                    try {
                        billItem = buildBillItem(price, qty, price.getDesc());
                        if (billItem != null) {
                            billItem.setItemDisplayCode(med.getMedical().getProdCode());
                        }
                    } catch (Exception eee) {
                        MessageDialog.error(this, "angal.newbill.invalidquantitypleasetryagain.msg");
                    }
                } else {
                    MessageDialog.error(this, "angal.newbill.stocknotavailableforitem");
                }

            } else if (price.getGroup().equals("EXA") || price.getGroup().equals("OPE")) {
                try {
                    billItem = buildBillItem(price, 1, price.getDesc());
                } catch (OHServiceException e) {
                    throw new RuntimeException(e);
                }
            } else if (price.getGroup().equals("OTH")) {
                try {
                    othPrices = pricesOthersManager.getOthers();
                } catch (OHServiceException e) {
                    throw new RuntimeException(e);
                }

                PricesOthers pricesOther = null;
                if (othPrices != null) {
                    Price finalPrice1 = price;
                    pricesOther = othPrices.stream()
                            .filter(p -> p.getId() == Integer.parseInt(finalPrice1.getItem()))
                            .findFirst()
                            .orElse(null);
                }

                try {
                    billItem = buildBillItem(price, qty, price.getDesc());
                } catch (OHServiceException e) {
                    throw new RuntimeException(e);
                }
                if (billItem != null && pricesOther != null) {
                    billItem.setItemDisplayCode(pricesOther.getCode());
                }

            }

        } else if (selectedItem instanceof PricesOthers) {
            final PricesOthers othr = (PricesOthers) selectedItem;

            price = prcListArray.stream()
                    .filter(p -> "OTH".equals(p.getGroup()))
                    .filter(p -> p.getItem() != null)
                    .filter(p -> {
                        try {
                            return Integer.parseInt(p.getItem()) == othr.getId();
                        } catch (Exception e) {
                            return false;
                        }
                    })
                    .findFirst()
                    .orElse(null);

            try {
                othPrices = pricesOthersManager.getOthers();
            } catch (OHServiceException e) {
                throw new RuntimeException(e);
            }

            PricesOthers pricesOther = null;
            if (othPrices != null) {
                Price finalPrice = price;
                if (finalPrice != null) {
                    pricesOther = othPrices.stream()
                        .filter(p -> p.getId() == Integer.parseInt(finalPrice.getItem()))
                        .findFirst()
                        .orElse(null);
                } else {
                    JOptionPane.showMessageDialog(
                        PatientBillEdit.this,
                        MessageBundle.getMessage("angal.newbill.itemhasnullprice")
                    );
                    return;
                }
            }

            price = getPrice(othr);
            try {
                billItem = buildBillItem(price, qty, price.getDesc());
            } catch (OHServiceException e) {
                throw new RuntimeException(e);
            }
            if (billItem != null && pricesOther != null) {
                billItem.setItemDisplayCode(pricesOther.getCode());
            }
        }

        if (billItem != null) {
            billItem.setItemAmount(getVariablePriceAmount(price, billItem.getItemAmount()));
        }
        selectedBillItem = billItem;
        loadFields();
    }

	private void removePayment(int row) {
		if (!isPaymentRemovable()) {
			MessageDialog.error(this, "angal.newbill.youcannotdeletepastpayments.msg");
			return;
		}
		if (row != -1 && row < payItems.size()) {
			payItems.remove(row);
			modified = true;
			updateTotals();
			updateGUI();
		} else {
			MessageDialog.error(this, "angal.newbill.youcannotdeletepastpayments.msg");
		}
	}

	public class BillTableModel implements TableModel {
		public BillTableModel() {
		}

		@Override
		public Class<?> getColumnClass(int i) {
			return billClasses[i].getClass();
		}

		@Override
		public int getColumnCount() {
			return billClasses.length;
		}

		@Override
		public int getRowCount() {
			if (billItems == null) {
				return 0;
			}
			return billItems.size();
		}

		@Override
		public Object getValueAt(int r, int c) {
			BillItems item = billItems.get(r);
			if (c == -1) {
				return item;
			}
			if (c == 0) {
				return item.getItemDescription();
			}
			if (c == 1) {
				return item.getItemQuantity();
			}
			if (c == 2) {
				BigDecimal qty = new BigDecimal(item.getItemQuantity());
				BigDecimal amount = new BigDecimal(Double.toString(item.getItemAmount()));
				return amount.multiply(qty).doubleValue();
			}
			return null;
		}

		@Override
		public boolean isCellEditable(int r, int c) {
			return c == 1;
		}

		@Override
		public void setValueAt(Object item, int r, int c) {
		}

		@Override
		public void addTableModelListener(TableModelListener l) {
		}

		@Override
		public String getColumnName(int columnIndex) {
			return billColumnNames[columnIndex];
		}

		@Override
		public void removeTableModelListener(TableModelListener l) {
		}
	}

	public class PaymentTableModel implements TableModel {

		public PaymentTableModel() {
			updateBalance();
		}

		@Override
		public void addTableModelListener(TableModelListener l) {
		}

		@Override
		public Class<?> getColumnClass(int columnIndex) {
			return paymentClasses[columnIndex].getClass();
		}

		@Override
		public int getColumnCount() {
			return paymentClasses.length;
		}

		@Override
		public String getColumnName(int columnIndex) {
			return null;
		}

		@Override
		public int getRowCount() {
			return payItems.size();
		}

		@Override
		public Object getValueAt(int r, int c) {
			if (c == -1) {
				return payItems.get(r);
			}
			if (c == 0) {
				BillPayments payment = payItems.get(r);

				String paymentUser = payment.getUser();

				return formatDateTime(payment.getDate())
						+ (paymentUser != null && !paymentUser.isBlank()
						? " [" + paymentUser + "]"
						: "");
			}
			if (c == 1) {
				return payItems.get(r).getAmount();
			}
			return null;
		}
		@Override
		public boolean isCellEditable(int rowIndex, int columnIndex) {
			return true;
		}

		@Override
		public void removeTableModelListener(TableModelListener l) {
		}

		@Override
		public void setValueAt(Object value, int rowIndex, int columnIndex) {
		}
	}

	private final class JTableTotalModel extends DefaultTableModel {

		private static final long serialVersionUID = 1L;
		Class<?>[] types = new Class<?>[] { JLabel.class, JLabel.class, Double.class };

		private JTableTotalModel() {
			super(new Object[][] { { "<html><b>" + MessageBundle.getMessage("angal.common.total.txt").toUpperCase() + "</b></html>", currencyCod, total } },
					new String[] { "", "", "" });
		}
		@Override
		public Class<?> getColumnClass(int columnIndex) {
			return types[columnIndex];
		}
		@Override
		public boolean isCellEditable(int row, int column) {
			return false;
		}
	}

	public String formatDateTime(LocalDateTime time) {
		return DATE_TIME_FORMATTER.format(time);
	}

	private final class JTableBalanceModel extends DefaultTableModel {

		private static final long serialVersionUID = 1L;
		Class<?>[] types = new Class<?>[] { JLabel.class, JLabel.class, Double.class };

		private JTableBalanceModel() {
			super(new Object[][] {
							{ "<html><b>" + MessageBundle.getMessage("angal.newbill.balance.txt").toUpperCase() + "</b></html>", currencyCod, balance } },
					new String[] { "", "", "" });
		}

		@Override
		public Class<?> getColumnClass(int columnIndex) {
			return types[columnIndex];
		}

		@Override
		public boolean isCellEditable(int row, int column) {
			return false;
		}
	}

    private final class JTableBigTotalModel extends DefaultTableModel {

        private static final long serialVersionUID = 1L;
        Class< ? >[] types = new Class< ? >[] { JLabel.class, JLabel.class, Double.class, };

        private JTableBigTotalModel() {
            super(new Object[][] { { "<html><b>" + MessageBundle.getMessage("angal.newbill.topay.txt") + "</b></html>", currencyCod, bigTotal } },
                    new String[] { "", "", "" });
        }
        @Override
        public Class< ? > getColumnClass(int columnIndex) {
            return types[columnIndex];
        }
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    }
}