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
package org.isf.patient.gui;

import java.awt.BorderLayout;
import java.awt.GridBagLayout;
import java.awt.GridBagConstraints;
import java.awt.FlowLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.AWTEvent;
import java.awt.Insets;
import java.awt.Color;
import java.awt.Image;
import java.awt.event.ActionListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.EventListener;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Set;
import java.util.Objects;
import java.util.StringTokenizer;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JTextField;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JLabel;
import javax.swing.JDialog;
import javax.swing.JTable;
import javax.swing.JButton;
import javax.swing.JScrollPane;
import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.BorderFactory;
import javax.swing.ListSelectionModel;
import javax.swing.JOptionPane;
import javax.swing.BoxLayout;
import javax.swing.WindowConstants;
import javax.swing.ButtonGroup;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.ScrollPaneConstants;
import javax.swing.JComponent;
import javax.swing.ImageIcon;
import javax.swing.border.Border;
import javax.swing.border.TitledBorder;
import javax.swing.event.EventListenerList;
import javax.swing.table.DefaultTableModel;

import org.hibernate.LazyInitializationException;
import org.isf.agetype.manager.AgeTypeBrowserManager;
import org.isf.agetype.model.AgeType;
import org.isf.anamnesis.gui.PatientHistoryEdit;
import org.isf.anamnesis.manager.PatientHistoryManager;
import org.isf.anamnesis.model.PatientHistory;
import org.isf.anamnesis.model.PatientPatientHistory;
import org.isf.country.model.Country;
import org.isf.country.service.CountryIoOperations;
import org.isf.generaldata.GeneralData;
import org.isf.generaldata.MessageBundle;
import org.isf.menu.manager.Context;
import org.isf.partner.manager.PartnerBrowserManager;
import org.isf.partner.model.Partner;
import org.isf.patconsensus.manager.PatientConsensusBrowserManager;
import org.isf.patconsensus.model.PatientConsensus;
import org.isf.patient.manager.PatientBrowserManager;
import org.isf.patient.model.Patient;
import org.isf.patient.model.PatientProfilePhoto;
import org.isf.priceslist.manager.PriceListManager;
import org.isf.priceslist.model.PriceList;
import org.isf.reductionplan.manager.PatientReductionPlanManager;
import org.isf.reductionplan.gui.ReductionPlanChooser;
import org.isf.reductionplan.manager.ReductionPlanManager;
import org.isf.reductionplan.model.ReductionPlan;
import org.isf.utils.exception.OHServiceException;
import org.isf.utils.exception.gui.OHServiceExceptionUtil;
import org.isf.utils.image.ImageUtil;
import org.isf.utils.jobjects.GoodDateChooser;
import org.isf.utils.jobjects.MessageDialog;
import org.isf.video.gui.PatientPhotoPanel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 */
public class PatientInsertExtended extends JDialog {

	private static final long serialVersionUID = -827831581202765055L;

	private static final Logger LOGGER = LoggerFactory.getLogger(PatientInsertExtended.class);

	private PatientHistoryManager patientHistoryManager = Context.getApplicationContext().getBean(PatientHistoryManager.class);
	private PatientConsensusBrowserManager patientConsensusManager = Context.getApplicationContext().getBean(PatientConsensusBrowserManager.class);
    private ReductionPlanManager reductionPlanManager = Context.getApplicationContext().getBean(ReductionPlanManager.class);
    private PatientReductionPlanManager patientReductionPlanManager = Context.getApplicationContext().getBean(PatientReductionPlanManager.class);
    private final javax.swing.DefaultListModel<ReductionPlan> hospitalPlansModel = new javax.swing.DefaultListModel<>();
    private PriceListManager priceListManager = Context.getApplicationContext().getBean(PriceListManager.class);

	private final EventListenerList patientListeners = new EventListenerList();

	private PatientHistory patientHistory;

	public interface PatientListener extends EventListener {

		void patientUpdated(AWTEvent e);

		void patientInserted(AWTEvent e);
	}

	public void addPatientListener(PatientListener l) {
		patientListeners.add(PatientListener.class, l);
	}

	public void removePatientListener(PatientListener listener) {
		patientListeners.remove(PatientListener.class, listener);
	}

	private void firePatientInserted(Patient aPatient) {
		AWTEvent event = new AWTEvent(aPatient, AWTEvent.RESERVED_ID_MAX + 1) {

			private static final long serialVersionUID = -6853617821516727564L;

		};

		EventListener[] listeners = patientListeners.getListeners(PatientListener.class);
		for (EventListener listener : listeners) {
			((PatientListener) listener).patientInserted(event);
		}
	}

	private void firePatientUpdated(Patient aPatient) {
		AWTEvent event = new AWTEvent(aPatient, AWTEvent.RESERVED_ID_MAX + 1) {

			private static final long serialVersionUID = 7777830932867901993L;

		};

		EventListener[] listeners = patientListeners.getListeners(PatientListener.class);
		for (EventListener listener : listeners) {
			((PatientListener) listener).patientUpdated(event);
		}
	}

	// COMPONENTS: Main
	private JPanel jMainPanel;
	private boolean insert;
	private boolean justSave = false;
	private Patient patient;

	private PatientConsensus consensus;

	private PatientBrowserManager patientBrowserManager = Context.getApplicationContext().getBean(PatientBrowserManager.class);
	private AgeTypeBrowserManager ageTypeBrowserManager = Context.getApplicationContext().getBean(AgeTypeBrowserManager.class);
	// COMPONENTS: Data
	private JPanel jDataPanel;

	private JPanel partnerPanel;
	private JTable partnerTable;
	private DefaultTableModel partnerTableModel;
	private JButton addPartnerButton;
	private JButton removePartnerButton;
	private JScrollPane partnerScrollPane;

	// COMPONENTS: Anagraph
	private JPanel jDataContainPanel;
	private JPanel jAnagraphPanel;

	// First Name Components:
	private JPanel jFirstName;
	private JPanel jFirstNameLabelPanel;
	private JPanel jFirstNameFieldPanel;
	private JLabel jFirstNameLabel;
	private JTextField jFirstNameTextField;

	// Second Name Components:
	private JPanel jSecondName;
	private JPanel jSecondNameLabelPanel;
	private JPanel jSecondNameFieldPanel;
	private JLabel jSecondNameLabel;
	private JTextField jSecondNameTextField;

	// AgeTypeSelection:
	private JPanel jAgeType;
	private JPanel jAgeTypeButtonGroup;
	private JPanel jAgeTypeSelection;
	private JPanel jAgeTypeBirthDatePanel;
	private JRadioButton jAgeTypeAge;
	private JRadioButton jAgeTypeBirthDate;
	private JRadioButton jAgeTypeDescription;

	// Age Components:
	private JPanel jAge;
	private JTextField jAgeYears;
	private JTextField jAgeMonths;
	private JTextField jAgeDays;
	private int years = 0;
	private int months = 0;
	private int days = 0;

	private JPanel jPhonePanel;
	private JPanel jPhoneCodePanel;
	private JTextField jPhoneCodeTextField;
	private JTextField jLocalNumberTextField;

	// BirthDate Components:
	private JPanel jBirthDate;
	private JPanel jBirthDateLabelPanel;
	private JLabel jBirthDateLabel;
	private JPanel jBirthDateGroupPanel;
	private LocalDate birthDate;
	private JLabel jBirthDateAge;

	// AgeDescription Components:
	private int ageType;
	private int ageTypeMonths;
	private JPanel jAgeDesc;
	private JPanel jAgeDescPanel;
	private JPanel jAgeMonthsPanel;
	private JComboBox jAgeDescComboBox;
	private JComboBox jAgeMonthsComboBox;
	private JLabel jAgeMonthsLabel;

	// Nouveaux champs
	private JPanel jBirthPlacePanel;
	private JTextField jBirthPlaceTextField;

	private JPanel jBirthPlace;
	private JPanel jBirthPlaceLabelPanel;
	private JPanel jBirthPlaceFieldPanel;

	private JPanel jNumberOfChildrenPanel;
	private JTextField jNumberOfChildrenTextField;

	private JPanel jGeographicPositionPanel;
	private JComboBox<String> jGeographicPositionComboBox;

	private JPanel jParentsResidencePanel;
	private JTextField jParentsResidenceTextField;

	private JPanel jTransportMeansPanel;
	private JTextField jTransportMeansTextField;

	private JPanel jBlamaPanel;
	private JTextField jBlamaTextField;

	private JPanel jCountryPanel;
	private JComboBox<Country> jCountryComboBox;

	private JPanel jAffiliatedPatientPanel;
	private JCheckBox jAffiliatedCheckBox;
	private JTextField jAffiliatedPatientTextField;
	private JButton jAffiliatedPatientSearchButton;
	private JButton jAffiliatedPatientClearButton;

	// Sex Components:
	private JPanel jSexPanel;
	private JPanel jSexLabelPanel;
	private JRadioButton radiof;
	private JRadioButton radiom;

	// Address Components:
	private JPanel jAddress;
	private JPanel jAddressLabelPanel;
	private JPanel jAddressFieldPanel;
	private JTextField jAddressTextField;

	// Address Components:
	private JPanel jTaxCodePanel;
	private JPanel jTaxCodeLabelPanel;
	private JPanel jTaxCodeFieldPanel;
	private JTextField jTaxCodeTextField;

	// City Components:
	private JPanel jCity;
	private JPanel jCityLabelPanel;
	private JPanel jCityFieldPanel;
	private JTextField jCityTextField;

	// NextKin Components:
	private JPanel jNextKin;
	private JPanel jNextKinLabelPanel;
	private JPanel jNextKinFieldPanel;
	private JTextField jNextKinTextField;

	// Telephone Components:
	private JPanel jTelephone;
	private JPanel jTelephoneLabelPanel;

	// COMPONENTS: Extension
	private JPanel jExtensionContent;

	// BloodType Components:
	private JPanel jBloodTypePanel;
	private JComboBox jBloodTypeComboBox;

	// Father Components:
	private JPanel jFatherPanelOptions;
	private JPanel jFatherPanel;
	private JTextField jFatherNameTextField;
	private JPanel jFatherAlivePanel;
	private JRadioButton jFatherDead;
	private JRadioButton jFatherAlive;
	private JRadioButton jFatherUnknown;

	// Mother Components:
	private JPanel jMotherOptions;
	private JPanel jMotherPanel;
	private JTextField jMotherNameTextField;
	private JPanel jMotherAlivePanel;
	private JRadioButton jMotherDead;
	private JRadioButton jMotherAlive;
	private JRadioButton jMotherUnknown;

	// Profession Components:
	private JPanel jProfessionPanel;
	private JComboBox jProfessionComboBox;

	// ParentTogether Components:
	private JPanel jParentPanel;
	private JPanel jParentNoPanel;
	private JRadioButton jParentYes;
	private JRadioButton jParentNo;
	private JRadioButton jParentUnknown;

	// HasInsurance Components:
	private JPanel jInsurancePanel;
	private JPanel jInsuranceNoPanel;
	private JRadioButton jInsuranceYes;
	private JRadioButton jInsuranceNo;
	private JRadioButton jInsuranceUnknown;

	// MaritalStatus Components:
	private JPanel jMaritalPanel;
	private JComboBox jMaritalStatusComboBox;

	// COMPONENTS: Note
	private JPanel jRightPanel;
	private JScrollPane jNoteScrollPane;
	private JTextArea jNoteTextArea;

	// COMPONENTS: Buttons
	private JPanel jButtonPanel;
	private JButton jOkButton;
	private JButton jAnamnesisButton;
	private JButton jCancelButton;
	private JButton jCountryAddButton;

	private JLabel labelRequiredFields;

	private PatientPhotoPanel photoPanel;

    private JPanel billingPanel;
    private JButton hospitalPlansButton;
    JComboBox<Object> priceListComboBox;

	private final int HGAP = 5;
	private final int VGAP = 1;

    /**
	 * This method initializes
	 *
	 * @param owner
	 */
	public PatientInsertExtended(JFrame owner, Patient old, boolean inserting) {
		super(owner, true);
		patient = old;
		insert = inserting;

		initialize();
	}

	public PatientInsertExtended(JDialog owner, Patient old, boolean inserting) {
		super(owner, true);
		patient = old;
		insert = inserting;

		initialize();
	}

	private void initialize() {
		this.setContentPane(getJContainPanel());
		if (insert) {
			this.setTitle(MessageBundle.getMessage("angal.patient.newpatient.title"));
		} else {
			this.setTitle(MessageBundle.getMessage("angal.patient.editpatient.title"));
			try {
				patient = patientBrowserManager.getPatientWithPartnersById(patient.getCode());
			} catch (OHServiceException e) {
				OHServiceExceptionUtil.showMessages(e);
			}
		}
		pack();
		setResizable(true);
		setLocationRelativeTo(null);

		if (!insert) {
			initializePhoneFields();
			if (GeneralData.PARTNERSMODULEENABLED) {
				loadPatientPartners();
			}
		}
	}

	/**
	 * Initializes the phone fields when editing an existing patient.
	 * Matches the stored phone number against known country phone codes
	 * to correctly split code and local number, even for patients registered
	 * before the code/number split was introduced.
	 */
	private void initializePhoneFields() {
		if (insert || patient == null || patient.getTelephone() == null || patient.getTelephone().isEmpty()) {
			return;
		}

		String fullPhone = patient.getTelephone().trim();
		String phoneCode = "+";
		String localNumber = "";

		if (fullPhone.startsWith("+")) {

			int firstSpace = fullPhone.indexOf(' ');
			if (firstSpace > 1) {
				String candidateCode  = fullPhone.substring(0, firstSpace);
				String candidateLocal = fullPhone.substring(firstSpace + 1).trim();

				if (isKnownPhoneCode(candidateCode)) {
					phoneCode   = candidateCode;
					localNumber = candidateLocal;
				}
			}

			if (phoneCode.equals("+")) {
				String digits = fullPhone.substring(1);
				for (int len = 4; len >= 1; len--) {
					if (digits.length() > len) {
						String candidate = "+" + digits.substring(0, len);
						if (isKnownPhoneCode(candidate)) {
							phoneCode   = candidate;
							localNumber = digits.substring(len);
							break;
						}
					}
				}
			}

			if (phoneCode.equals("+")) {
				localNumber = fullPhone;
			}

		} else {
			localNumber = fullPhone;
		}

		if (jPhoneCodeTextField != null) {
			jPhoneCodeTextField.setText(phoneCode);
		}
		if (jLocalNumberTextField != null) {
			jLocalNumberTextField.setText(localNumber);
		}
	}

	private String buildPhoneNumber(String phoneCode, String localNumber) {
		String normalizedCode = "+".equals(phoneCode) ? "" : phoneCode;
		String normalizedLocalNumber = localNumber.replace(" ", "");
		if (normalizedLocalNumber.isEmpty()) {
			return "";
		}
		if (normalizedCode.isEmpty()) {
			return normalizedLocalNumber;
		}
		return normalizedCode + " " + normalizedLocalNumber;
	}

	private boolean isKnownPhoneCode(String candidate) {
		if (jCountryComboBox == null) {
			return false;
		}
		for (int i = 0; i < jCountryComboBox.getItemCount(); i++) {
			Country c = jCountryComboBox.getItemAt(i);
			if (c != null && c.getPhoneCode() != null) {
				String code = c.getPhoneCode().trim();
				if (!code.startsWith("+")) {
					code = "+" + code;
				}
				if (code.equals(candidate)) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * This method initializes the Partner panel
	 * @return javax.swing.JPanel
	 */
	private JPanel getJPartnerPanel() {
		if (partnerPanel == null) {
			partnerPanel = new JPanel(new BorderLayout());
			partnerPanel.setBorder(BorderFactory.createCompoundBorder(
					BorderFactory.createTitledBorder(MessageBundle.getMessage("angal.patient.partner.border")),
					BorderFactory.createEmptyBorder(5, 5, 5, 5)));

			String[] columns = {
					MessageBundle.getMessage("angal.patient.partner.name"),
					MessageBundle.getMessage("angal.patient.partner.type"),
					MessageBundle.getMessage("angal.patient.partner.reductionplans"),
					"ID"
			};

			partnerTableModel = new DefaultTableModel(columns, 0) {
				@Override
				public boolean isCellEditable(int row, int column) {
					return false;
				}
			};

			partnerTable = new JTable(partnerTableModel);
			partnerTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

			partnerTable.getColumnModel().getColumn(3).setMinWidth(0);
			partnerTable.getColumnModel().getColumn(3).setMaxWidth(0);
			partnerTable.getColumnModel().getColumn(3).setWidth(0);

			JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
			addPartnerButton = new JButton(MessageBundle.getMessage("angal.patient.partner.add.btn"));
			removePartnerButton = new JButton(MessageBundle.getMessage("angal.patient.partner.remove.btn"));

			addPartnerButton.addActionListener(e -> showAddMultiplePartnersDialog());
			removePartnerButton.addActionListener(e -> removeSelectedPartner());
			JButton partnerPlansButton = new JButton(MessageBundle.getMessage("angal.patient.partner.reductionplans.btn"));
			partnerPlansButton.addActionListener(e -> editSelectedPartnerPlans());

			buttonPanel.add(addPartnerButton);
			buttonPanel.add(removePartnerButton);
			buttonPanel.add(partnerPlansButton);

			partnerScrollPane = new JScrollPane(partnerTable);
			partnerScrollPane.setPreferredSize(new Dimension(180, 120));

			partnerPanel.add(partnerScrollPane, BorderLayout.CENTER);
			partnerPanel.add(buttonPanel, BorderLayout.SOUTH);
		}
		return partnerPanel;
	}

	private void loadPatientPartners() {
		partnerTableModel.setRowCount(0);
		if (patient != null && patient.getCode() != 0 && !insert) {
			Set<Partner> partners = patient.getPartners();
			for (Partner p : partners) {
				String typeDesc = p.getType() != null ? p.getType().getDescription() : "";
				String plans = "";
				try {
					plans = patientReductionPlanManager.getPatientPartnerPlans(patient.getCode(), p.getCode()).stream()
							.map(ReductionPlan::getDescription)
							.collect(java.util.stream.Collectors.joining(", "));
				} catch (OHServiceException e) {
					LOGGER.error(e.getMessage(), e);
				}
				partnerTableModel.addRow(new Object[]{
						p.getName(),
						typeDesc,
						plans,
						p.getCode()
				});
			}
			try {
				hospitalPlansModel.clear();
				for (ReductionPlan plan : patientReductionPlanManager.getPatientReductionPlans(patient.getCode())) {
					hospitalPlansModel.addElement(plan);
				}
			} catch (OHServiceException e) {
				LOGGER.error(e.getMessage(), e);
			}
		}
	}

	/**
	 * Remove selected partner association
	 */
	private void removeSelectedPartner() {
		int row = partnerTable.getSelectedRow();
		if (row < 0) {
			MessageDialog.info(this, MessageBundle.getMessage("angal.common.pleaseselectarow.msg"));
			return;
		}

		String partnerName = (String) partnerTableModel.getValueAt(row, 0);
		int partnerId = (int) partnerTableModel.getValueAt(row, 3);

		Partner partnerToRemove = null;
		for (Partner p : patient.getPartners()) {
			if (p.getCode() == partnerId) {
				partnerToRemove = p;
				break;
			}
		}

		if (partnerToRemove != null) {
			int confirm = MessageDialog.yesNo(this,
					MessageBundle.formatMessage("angal.patient.partner.remove.confirm", partnerName),
					MessageBundle.getMessage("angal.common.delete"));

			if (confirm == JOptionPane.YES_OPTION) {
				try {
					patient.removePartner(partnerToRemove);
					patient = patientBrowserManager.savePatient(patient);
					// the reduction plans of the partner do not apply anymore to the patient
					patientReductionPlanManager.removePatientPartnerPlans(patient, partnerToRemove);
					patient = patientBrowserManager.getPatientWithPartnersById(patient.getCode());
					loadPatientPartners();
					MessageDialog.info(this, MessageBundle.formatMessage("angal.patient.partner.removed.success", partnerName));
				} catch (OHServiceException e) {
					OHServiceExceptionUtil.showMessages(e);
					MessageDialog.error(this, MessageBundle.getMessage("angal.patient.partner.remove.error"));
				}
			}
		}
	}

	/**
	 * Lets the user choose the reduction plans of a partner that apply to the patient.
	 */
	private void choosePartnerPlans(Partner partner) {
		try {
			List<ReductionPlan> available = reductionPlanManager.getPartnerPlans(partner.getCode());
			List<ReductionPlan> current = patientReductionPlanManager.getPatientPartnerPlans(patient.getCode(), partner.getCode());
			if (available.isEmpty() && current.isEmpty()) {
				MessageDialog.info(this, MessageBundle.formatMessage("angal.patient.partner.noreductionplan.fmt.msg", partner.getName()));
				return;
			}
			List<ReductionPlan> chosen = ReductionPlanChooser.choose(this,
					MessageBundle.formatMessage("angal.patient.partner.reductionplans.fmt.title", partner.getName()),
					available, current, patientReductionPlanManager);
			if (chosen != null) {
				patientReductionPlanManager.setPatientPartnerPlans(patient, partner, chosen);
			}
		} catch (OHServiceException e) {
			OHServiceExceptionUtil.showMessages(e);
		}
	}

	private void editSelectedPartnerPlans() {
		int row = partnerTable.getSelectedRow();
		if (row < 0) {
			MessageDialog.info(this, MessageBundle.getMessage("angal.common.pleaseselectarow.msg"));
			return;
		}
		int partnerId = (int) partnerTableModel.getValueAt(row, 3);
		patient.getPartners().stream()
				.filter(p -> p.getCode() == partnerId)
				.findFirst()
				.ifPresent(partner -> {
					choosePartnerPlans(partner);
					loadPatientPartners();
				});
	}

	/**
	 * Show dialog to add multiple partners to current patient
	 */
	private void showAddMultiplePartnersDialog() {
		if (insert) {
			MessageDialog.info(this, MessageBundle.getMessage("angal.patient.partner.savefirst.msg"));
			return;
		}

		JDialog dialog = new JDialog(this, MessageBundle.getMessage("angal.patient.partner.add.multiple.title"), true);
		dialog.setLayout(new BorderLayout(10, 10));
		dialog.setSize(500, 400);
		dialog.setLocationRelativeTo(this);

		JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
		mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

		JPanel listPanel = new JPanel(new BorderLayout());
		listPanel.setBorder(BorderFactory.createTitledBorder(
				MessageBundle.getMessage("angal.patient.partner.select.multiple")));

		List<Partner> allPartners;
		try {
			allPartners = Context.getApplicationContext().getBean(PartnerBrowserManager.class).getPartners();
		} catch (OHServiceException e) {
			OHServiceExceptionUtil.showMessages(e);
			return;
		}

		String[] columns = {
				MessageBundle.getMessage("angal.common.select"),
				MessageBundle.getMessage("angal.partner.name.col"),
				MessageBundle.getMessage("angal.partner.type.col")
		};

		DefaultTableModel tableModel = new DefaultTableModel(columns, 0) {
			@Override
			public Class<?> getColumnClass(int columnIndex) {
				return columnIndex == 0 ? Boolean.class : String.class;
			}

			@Override
			public boolean isCellEditable(int row, int column) {
				return column == 0;
			}
		};

		Set<Partner> currentPartners = patient.getPartners();
		for (Partner partner : allPartners) {
			String typeDesc = partner.getType() != null ? partner.getType().getDescription() : "";
			boolean alreadyAssociated = currentPartners.contains(partner);
			tableModel.addRow(new Object[]{alreadyAssociated, partner.getName(), typeDesc});
		}

		JTable partnerTable = new JTable(tableModel);
		partnerTable.addMouseListener(new java.awt.event.MouseAdapter() {
			@Override
			public void mouseClicked(java.awt.event.MouseEvent e) {
				if (e.getClickCount() == 2 && !e.isConsumed()) {
					int viewRow = partnerTable.rowAtPoint(e.getPoint());
					int col = partnerTable.columnAtPoint(e.getPoint());
					if (viewRow >= 0 && col > 0) {
						int modelRow = partnerTable.convertRowIndexToModel(viewRow);
						if (modelRow >= 0 && modelRow < tableModel.getRowCount()) {
							e.consume();
							boolean currentVal = Boolean.TRUE.equals(tableModel.getValueAt(modelRow, 0));
							tableModel.setValueAt(!currentVal, modelRow, 0);
						}
					}
				}
			}
		});
		partnerTable.getColumnModel().getColumn(0).setMaxWidth(80);
		partnerTable.getColumnModel().getColumn(0).setPreferredWidth(80);
		partnerTable.getColumnModel().getColumn(0).setResizable(false);
		partnerTable.getColumnModel().getColumn(1).setPreferredWidth(200);
		partnerTable.getColumnModel().getColumn(2).setPreferredWidth(150);

		JScrollPane scrollPane = new JScrollPane(partnerTable);
		scrollPane.setPreferredSize(new Dimension(450, 250));
		listPanel.add(scrollPane, BorderLayout.CENTER);

		JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
		JButton okButton = new JButton(MessageBundle.getMessage("angal.common.ok.btn"));
		JButton cancelButton = new JButton(MessageBundle.getMessage("angal.common.cancel.btn"));

		okButton.addActionListener(e -> {
			if (partnerTable.isEditing()) {
				partnerTable.getCellEditor().stopCellEditing();
			}
			// the rows of the table are in the same order as allPartners
			List<Partner> newPartners = new ArrayList<>();
			List<Partner> removedPartners = new ArrayList<>();
			for (int i = 0; i < tableModel.getRowCount(); i++) {
				Partner partner = allPartners.get(i);
				boolean selected = Boolean.TRUE.equals(tableModel.getValueAt(i, 0));
				boolean associated = patient.getPartners().contains(partner);
				if (selected && !associated) {
					newPartners.add(partner);
				} else if (!selected && associated) {
					removedPartners.add(partner);
				}
			}

			if (newPartners.isEmpty() && removedPartners.isEmpty()) {
				dialog.dispose();
				return;
			}

			newPartners.forEach(patient::addPartner);
			removedPartners.forEach(patient::removePartner);

			try {
				patient = patientBrowserManager.savePatient(patient);
				// the reduction plans of the removed partners do not apply anymore to the patient
				for (Partner partner : removedPartners) {
					patientReductionPlanManager.removePatientPartnerPlans(patient, partner);
				}
				patient = patientBrowserManager.getPatientWithPartnersById(patient.getCode());
				dialog.dispose();
				// choose, for each newly associated partner, the plans of that partner that apply to the patient
				for (Partner partner : newPartners) {
					choosePartnerPlans(partner);
				}
				loadPatientPartners();
				if (!newPartners.isEmpty()) {
					MessageDialog.info(this, MessageBundle.formatMessage(
							"angal.patient.partner.added.success", newPartners.size()));
				}
				if (!removedPartners.isEmpty()) {
					MessageDialog.info(this, MessageBundle.formatMessage("angal.patient.partner.removed.success",
							removedPartners.stream().map(Partner::getName).collect(java.util.stream.Collectors.joining(", "))));
				}
			} catch (OHServiceException ex) {
				OHServiceExceptionUtil.showMessages(ex);
			}
		});

		cancelButton.addActionListener(e -> dialog.dispose());

		buttonPanel.add(okButton);
		buttonPanel.add(cancelButton);

		mainPanel.add(listPanel, BorderLayout.CENTER);
		dialog.add(mainPanel, BorderLayout.CENTER);
		dialog.add(buttonPanel, BorderLayout.SOUTH);
		dialog.setVisible(true);
	}


	/**
	 * This method initializes jContainPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJContainPanel() {
		if (jMainPanel == null) {
			jMainPanel = new JPanel();
			jMainPanel.setLayout(new BorderLayout());
			JScrollPane scrollPane = new JScrollPane(getJDataPanel());
			scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
			scrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
			scrollPane.setBorder(BorderFactory.createEmptyBorder());
			jMainPanel.add(scrollPane, BorderLayout.CENTER);
			jMainPanel.add(getJButtonPanel(), BorderLayout.SOUTH);
		}
		return jMainPanel;
	}

	/**
	 * This method initializes jMainPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJDataPanel() {
		if (jDataPanel == null) {
			jDataPanel = new JPanel();
			jDataPanel.setLayout(new BoxLayout(jDataPanel, BoxLayout.X_AXIS));
			jDataPanel.add(getJDataContainPanel(), null);
			jDataPanel.add(getJRightPanel(), null);
			pack();
		}
		return jDataPanel;
	}

	/**
	 * This method initializes jButtonPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJButtonPanel() {
		if (jButtonPanel == null) {
			jButtonPanel = new JPanel();
			jButtonPanel.add(getJOkButton(), null);
			jButtonPanel.add(getJAnamnesisButton(), null);
			jButtonPanel.add(getJCancelButton(), null);
		}
		return jButtonPanel;
	}

	private JButton getJAnamnesisButton() {
		if (jAnamnesisButton == null) {
			jAnamnesisButton = new JButton(MessageBundle.getMessage("angal.anamnesis.open.anamnesis.btn"));
			jAnamnesisButton.setMnemonic(MessageBundle.getMnemonic("angal.opd.anamnesis.btn.key"));
			jAnamnesisButton.addActionListener(actionEvent -> {
				patientHistory = new PatientHistory();
				if (patient.getCode() != null) {
					patientHistory = Optional.ofNullable(this.patientHistoryManager.getByPatientId(patient.getCode())).orElse(patientHistory);
				}
				PatientPatientHistory pph = new PatientPatientHistory(patientHistory, patient);
				PatientHistoryEdit dialog = new PatientHistoryEdit(this, pph, false);
				dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
				dialog.pack();
				dialog.setLocationRelativeTo(null);
				dialog.setModal(insert);
				dialog.setVisible(true);
			});

		}
		return jAnamnesisButton;
	}

	/**
	 * This method initializes jOkButton
	 *
	 * @return javax.swing.JButton
	 */
	private JButton getJOkButton() {
		if (jOkButton == null) {
			jOkButton = new JButton(MessageBundle.getMessage("angal.common.ok.btn"));
			jOkButton.setMnemonic(MessageBundle.getMnemonic("angal.common.ok.btn.key"));
			jOkButton.addActionListener(actionEvent -> {
				boolean ok = true;
				String firstName = jFirstNameTextField.getText().trim();
				String secondName = jSecondNameTextField.getText().trim();
				String phoneCode = jPhoneCodeTextField.getText().trim();
				String localNumber = jLocalNumberTextField.getText().trim();

				if (localNumber.isEmpty()) {
					int answer = MessageDialog.yesNo(this,
							MessageBundle.getMessage("angal.patient.phone.local.empty.msg"));
					if (answer != JOptionPane.YES_OPTION) {
						return;
					}
				}

				if (firstName.isEmpty()) {
					MessageDialog.error(this, "angal.patient.insertfirstname.msg");
					return;
				}
				if (secondName.isEmpty()) {
					MessageDialog.error(this, "angal.patient.insertsecondname.msg");
					return;
				}
				if (!checkAge()) {
					MessageDialog.error(this, "angal.patient.insertage");
					return;
				}
				if (patient.getAffiliatedPatient() != null && patient.getCode() != null
						&& patient.getCode().equals(patient.getAffiliatedPatient().getCode())) {
					MessageDialog.error(this, MessageBundle.getMessage("angal.patient.affiliation.cannotselectsamepatient.msg"));
					return;
				}
				if (insert) {
					String name = firstName + ' ' + secondName;
					try {
						if (patientBrowserManager.isNamePresent(name)) {
							ok = switch (MessageDialog.yesNo(null, "angal.patient.thepatientisalreadypresent.msg")) {
								case JOptionPane.OK_OPTION -> true;
								case JOptionPane.NO_OPTION -> false;
								default -> ok;
							};
						}
					} catch (OHServiceException ex) {
						OHServiceExceptionUtil.showMessages(ex);
					}

					if (!consensus.isConsensusFlag()) {
						MessageDialog.error(null, "angal.patient.consensus.consensus.mandatory.msg");
						ok = false;
					}

					if (ok) {
						patient.setFirstName(firstName);
						patient.setSecondName(secondName);

						if (radiof.isSelected()) {
							patient.setSex('F');
						} else if (radiom.isSelected()) {
							patient.setSex('M');
						} else {
							MessageDialog.info(this, "angal.patient.pleaseselectasex.msg");
							return;
						}
						patient.setTaxCode(jTaxCodeTextField.getText().trim());
						patient.setAddress(jAddressTextField.getText().trim());
						patient.setCity(jCityTextField.getText().trim());
						patient.setBirthPlace(jBirthPlaceTextField.getText().trim());
						patient.setNextKin(jNextKinTextField.getText().trim());
						patient.setTelephone(buildPhoneNumber(phoneCode, localNumber));
						patient.setMotherName(jMotherNameTextField.getText().trim());
						if (jMotherAlive.isSelected()) {
							patient.setMother('A');
						} else {
							if (jMotherDead.isSelected()) {
								patient.setMother('D');
							} else {
								patient.setMother('U');
							}
						}
						patient.setFatherName(jFatherNameTextField.getText().trim());
						if (jFatherAlive.isSelected()) {
							patient.setFather('A');
						} else {
							if (jFatherDead.isSelected()) {
								patient.setFather('D');
							} else {
								patient.setFather('U');
							}
						}


						patient.setBloodType(jBloodTypeComboBox.getSelectedItem().toString());
						patient.setMaritalStatus(patientBrowserManager.getMaritalKey(jMaritalStatusComboBox.getSelectedItem().toString()));
						patient.setProfession(patientBrowserManager.getProfessionKey(jProfessionComboBox.getSelectedItem().toString()));
						if (jInsuranceYes.isSelected()) {
							patient.setHasInsurance('Y');
						} else {
							if (jInsuranceNo.isSelected()) {
								patient.setHasInsurance('N');
							} else {
								patient.setHasInsurance('U');
							}
						}

						if (jParentYes.isSelected()) {
							patient.setParentTogether('Y');
						} else {
							if (jParentNo.isSelected()) {
								patient.setParentTogether('N');
							} else {
								patient.setParentTogether('U');
							}
						}


                        PriceList priceList = (PriceList) priceListComboBox.getSelectedItem();

                        if (priceList != null && priceList.getId() != 0) {
                            patient.setPriceList(priceList);
                        } else {
                            patient.setPriceList(null);
                        }

						patient.setNote(jNoteTextArea.getText().trim());

						try {
							int children = Integer.parseInt(jNumberOfChildrenTextField.getText().trim());
							patient.setNumberOfChildren(children);
						} catch (NumberFormatException e) {
							patient.setNumberOfChildren(0);
						}

						String selectedPosition = (String) jGeographicPositionComboBox.getSelectedItem();
						if ("Dans l'air".equals(selectedPosition)) {
							patient.setGeographicPosition("dans_l_air");
						} else if ("Hors de l'air".equals(selectedPosition)) {
							patient.setGeographicPosition("hors_de_l_air");
						} else if ("Hors du district".equals(selectedPosition)) {
							patient.setGeographicPosition("hors_du_district");
						} else {
							patient.setGeographicPosition(null);
						}

						patient.setParentsResidence(jParentsResidenceTextField.getText().trim());
						if (GeneralData.BLAMAFIELDENABLED) {
							patient.setBlama(jBlamaTextField.getText().trim());
						}
						patient.setTransportMeans(jTransportMeansTextField.getText().trim());
						Country selectedCountry = (Country) jCountryComboBox.getSelectedItem();
						if (selectedCountry != null) {
							patient.setCountry(selectedCountry);
						}

						try {
							patient = patientBrowserManager.savePatient(patient);
							saveHospitalPlans();
							consensus.setPatient(patient);
							patientConsensusManager.updatePatientConsensus(consensus);
							if (patientHistory != null) {
								patientHistory.setPatientId(patient.getCode());
								patientHistoryManager.saveOrUpdate(patientHistory);
							}
							firePatientInserted(patient);
							if (justSave) {
								insert = false;
								justSave = false;
								this.requestFocus();
							} else {
								dispose();
							}
						} catch (OHServiceException ohServiceException) {
							OHServiceExceptionUtil.showMessages(ohServiceException);
							MessageDialog.error(null, "angal.common.datacouldnotbesaved.msg");
							LOGGER.error(ohServiceException.getMessage(), ohServiceException);
						}
					}
				} else {// Update
					if (!consensus.isConsensusFlag()) {
						MessageDialog.error(null, "angal.patient.consensus.consensus.mandatory.msg");
						return;
					}
					patient.setFirstName(firstName);
					patient.setSecondName(secondName);
					if (radiof.isSelected()) {
						patient.setSex('F');
					} else if (radiom.isSelected()) {
						patient.setSex('M');
					} else {
						MessageDialog.info(this, "angal.patient.pleaseselectasex.msg");
						return;
					}
					patient.setTaxCode(jTaxCodeTextField.getText().trim());
					patient.setAddress(jAddressTextField.getText().trim());
					patient.setCity(jCityTextField.getText().trim());
					patient.setBirthPlace(jBirthPlaceTextField.getText().trim());
					patient.setNextKin(jNextKinTextField.getText().trim());
					patient.setTelephone(buildPhoneNumber(phoneCode, localNumber));
					patient.setMotherName(jMotherNameTextField.getText().trim());

					if (jMotherAlive.isSelected()) {
						patient.setMother('A');
					} else {
						if (jMotherDead.isSelected()) {
							patient.setMother('D');
						} else {
							patient.setMother('U');
						}
					}
					patient.setFatherName(jFatherNameTextField.getText().trim());
					if (jFatherAlive.isSelected()) {
						patient.setFather('A');
					} else {
						if (jFatherDead.isSelected()) {
							patient.setFather('D');
						} else {
							patient.setFather('U');
						}
					}


                    PriceList priceList = (PriceList) priceListComboBox.getSelectedItem();

                    if (priceList != null && priceList.getId() != 0) {
                        patient.setPriceList(priceList);
                    } else {
                        patient.setPriceList(null);
                    }

					patient.setBloodType(jBloodTypeComboBox.getSelectedItem().toString());
					patient.setMaritalStatus(patientBrowserManager.getMaritalKey(jMaritalStatusComboBox.getSelectedItem().toString()));
					patient.setProfession(patientBrowserManager.getProfessionKey(jProfessionComboBox.getSelectedItem().toString()));

					if (jInsuranceYes.isSelected()) {
						patient.setHasInsurance('Y');
					} else {
						if (jInsuranceNo.isSelected()) {
							patient.setHasInsurance('N');
						} else {
							patient.setHasInsurance('U');
						}
					}

					if (jParentYes.isSelected()) {
						patient.setParentTogether('Y');
					} else {
						if (jParentNo.isSelected()) {
							patient.setParentTogether('N');
						} else {
							patient.setParentTogether('U');
						}
					}
					patient.setNote(jNoteTextArea.getText().trim());

					try {
						int children = Integer.parseInt(jNumberOfChildrenTextField.getText().trim());
						patient.setNumberOfChildren(children);
					} catch (NumberFormatException e) {
						patient.setNumberOfChildren(0);
					}

					String selectedPosition = (String) jGeographicPositionComboBox.getSelectedItem();
					if ("Dans l'air".equals(selectedPosition)) {
						patient.setGeographicPosition("dans_l_air");
					} else if ("Hors de l'air".equals(selectedPosition)) {
						patient.setGeographicPosition("hors_de_l_air");
					} else if ("Hors du district".equals(selectedPosition)) {
						patient.setGeographicPosition("hors_du_district");
					} else {
						patient.setGeographicPosition(null);
					}

					patient.setParentsResidence(jParentsResidenceTextField.getText().trim());
					if (GeneralData.BLAMAFIELDENABLED) {
						patient.setBlama(jBlamaTextField.getText().trim());
					}
					patient.setTransportMeans(jTransportMeansTextField.getText().trim());

					Country selectedCountry = (Country) jCountryComboBox.getSelectedItem();
					if (selectedCountry != null) {
						patient.setCountry(selectedCountry);
					}

					try {
						patient = patientBrowserManager.savePatient(patient);
						saveHospitalPlans();
						consensus.setPatient(patient);
						patientConsensusManager.updatePatientConsensus(consensus);
						if (patientHistory != null) {
							patientHistory.setPatientId(patient.getCode());
							patientHistoryManager.saveOrUpdate(patientHistory);
						}
						firePatientUpdated(patient);
						dispose();
					} catch (OHServiceException ex) {
						OHServiceExceptionUtil.showMessages(ex);
						MessageDialog.error(null, "angal.common.datacouldnotbesaved.msg");
					}
				}
			});

		}
		return jOkButton;
	}

	/**
	 * This method checks Age insertion
	 *
	 * @return javax.swing.JButton
	 */
	private boolean checkAge() {
		if (jAgeTypeAge.isSelected()) {
			try {
				years = Integer.parseInt(jAgeYears.getText());
				if (years < 0 || years > 120) {
					return false;
				}
				if (years > 100) {
					if (MessageDialog.yesNo(null, "angal.patient.confirmage.msg") == 1) {
						return false;
					}
				}
				months = Integer.parseInt(jAgeMonths.getText());
				days = Integer.parseInt(jAgeDays.getText());
				if (years == 0 && months == 0 && days == 0) {
					throw new NumberFormatException();
				}
				birthDate = LocalDate.now().minusYears(years).minusMonths(months).minusDays(days);
			} catch (NumberFormatException ex1) {
				MessageDialog.error(this, "angal.patient.insertvalidage.msg");
				return false;
			}
			patient.setAge(years);
			patient.setBirthDate(birthDate);
			patient.setAgetype("A");

		} else if (jAgeTypeBirthDate.isSelected()) {
			if (birthDate == null) {
				return false;
			}
			calcAge(birthDate);
			patient.setAge(years);
			patient.setBirthDate(birthDate);
			patient.setAgetype("B");

		} else if (jAgeTypeDescription.isSelected()) {
			int index = jAgeDescComboBox.getSelectedIndex();
			AgeType ageType = null;

			if (index > 0) {
				try {
					ageType = ageTypeBrowserManager.getTypeByCode(index);
				} catch (OHServiceException e) {
					OHServiceExceptionUtil.showMessages(e);
				}
			} else {
				return false;
			}

			years = ageType.getFrom();
			if (index == 1) {
				months = jAgeMonthsComboBox.getSelectedIndex();
				birthDate = LocalDate.now().minusYears(years).minusMonths(months);
				patient.setAgetype(ageType.getCode() + '/' + months);
			} else {
				birthDate = LocalDate.now().minusYears(years);
				patient.setAgetype(ageType.getCode());
			}
			patient.setAge(years);
			patient.setBirthDate(birthDate);
		}

		return true;
	}

	/**
	 * This method initializes jCancelButton
	 *
	 * @return javax.swing.JButton
	 */
	private JButton getJCancelButton() {
		if (jCancelButton == null) {
			jCancelButton = new JButton(MessageBundle.getMessage("angal.common.cancel.btn"));
			jCancelButton.setMnemonic(MessageBundle.getMnemonic("angal.common.cancel.btn.key"));
			jCancelButton.addActionListener(actionEvent -> dispose());
		}
		return jCancelButton;
	}

	/**
	 * This method initializes jBirthDate
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJBirthDate() {
		if (jBirthDate == null) {
			jBirthDate = new JPanel();
			GridBagLayout gridBagLayout = new GridBagLayout();
			gridBagLayout.columnWidths = new int[] { 0, 0 };
			gridBagLayout.rowHeights = new int[] { 0, 0 };
			gridBagLayout.columnWeights = new double[] { 0.0, 1.0 };
			gridBagLayout.rowWeights = new double[] { 0.0, 0.0 };
			jBirthDate.setLayout(gridBagLayout);
			GridBagConstraints gbcBirthDateLabelPanel = new GridBagConstraints();
			gbcBirthDateLabelPanel.anchor = GridBagConstraints.WEST;
			gbcBirthDateLabelPanel.gridx = 0;
			gbcBirthDateLabelPanel.gridy = 0;
			jBirthDate.add(getJBirthDateLabelPanel(), gbcBirthDateLabelPanel);
			GridBagConstraints gbcBirthDateGroupPanel = new GridBagConstraints();
			gbcBirthDateGroupPanel.fill = GridBagConstraints.HORIZONTAL;
			gbcBirthDateGroupPanel.anchor = GridBagConstraints.WEST;
			gbcBirthDateGroupPanel.gridx = 1;
			gbcBirthDateGroupPanel.gridy = 0;
			jBirthDate.add(getJBirthDateGroupPanel(), gbcBirthDateGroupPanel);
			GridBagConstraints gbcBirthDateAge = new GridBagConstraints();
			gbcBirthDateAge.anchor = GridBagConstraints.WEST;
			gbcBirthDateAge.gridx = 1;
			gbcBirthDateAge.gridy = 1;
			jBirthDate.add(getJBirthDateAge(), gbcBirthDateAge);
		}
		return jBirthDate;
	}

	private JLabel getJBirthDateAge() {
		if (jBirthDateAge == null) {
			jBirthDateAge = new JLabel(" ");
		}
		return jBirthDateAge;
	}

	private String formatYearsMonthsDays(int years, int months, int days) {
		return MessageBundle.formatMessage("angal.patient.ymd.fmt.msg", years, months, days);
	}

	/**
	 * This method initializes jBirthDateLabel
	 *
	 * @return javax.swing.JLabel
	 */
	private JLabel getJBirthDateLabel() {
		if (jBirthDateLabel == null) {
			jBirthDateLabel = new JLabel(MessageBundle.getMessage("angal.patient.birthdate"));
		}
		return jBirthDateLabel;
	}

	/**
	 * This method initializes jBirthDateGroupPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJBirthDateGroupPanel() {
		if (jBirthDateGroupPanel == null) {
			jBirthDateGroupPanel = new JPanel(new BorderLayout());

			if (!insert && patient.getBirthDate() != null) {
				birthDate = patient.getBirthDate();
			}

			GoodDateChooser jBirthDateChooser = new GoodDateChooser(birthDate, false);
			jBirthDateChooser.addDateChangeListener(event -> {
				LocalDate newDate = event.getNewDate();
				if (newDate != null) {
					calcAge(newDate);
					birthDate = newDate;
				} else {
					birthDate = null;
					getJBirthDateAge();
					jBirthDateAge.setText("");
				}
			});
			jBirthDateGroupPanel.add(jBirthDateChooser, BorderLayout.WEST);
		}
		return jBirthDateGroupPanel;
	}

	private void calcAge(LocalDate bdate) {
		Period p = Period.between(bdate, LocalDate.now());
		years = p.getYears();
		months = p.getMonths();
		days = p.getDays();
		getJBirthDateAge();
		jBirthDateAge.setText(formatYearsMonthsDays(years, months, days));
	}

	/**
	 * This method initializes jBirthDateLabelPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJBirthDateLabelPanel() {
		if (jBirthDateLabelPanel == null) {
			jBirthDateLabelPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			jBirthDateLabelPanel.add(getJBirthDateLabel(), BorderLayout.EAST);
		}
		return jBirthDateLabelPanel;
	}

	/**
	 * This method initializes jFirstNameTextField
	 *
	 * @return javax.swing.JTextField
	 */
	private JTextField getJFirstNameTextField() {
		if (jFirstNameTextField == null) {
			jFirstNameTextField = new JTextField(15);
			if (!insert) {
				jFirstNameTextField.setText(patient.getFirstName());
			}
		}
		return jFirstNameTextField;
	}

	/**
	 * This method initializes jSecondNamePanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJSecondNamePanel() {
		if (jSecondNameLabelPanel == null) {
			jSecondNameLabelPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			jSecondNameLabelPanel.add(getJSecondNameLabel(), BorderLayout.EAST);
		}
		return jSecondNameLabelPanel;
	}

	/**
	 * This method initializes jSecondNameTextField
	 *
	 * @return javax.swing.JTextField
	 */
	private JTextField getJSecondNameTextField() {
		if (jSecondNameTextField == null) {
			jSecondNameTextField = new JTextField(15);
			if (!insert) {
				jSecondNameTextField.setText(patient.getSecondName());
			}

		}
		return jSecondNameTextField;
	}

	/**
	 * This method initializes jSexPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getSexPanel() {
		if (jSexPanel == null) {
			jSexPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP,VGAP));
			ButtonGroup sexGroup = new ButtonGroup();
			radiom = new JRadioButton(MessageBundle.getMessage("angal.common.male.btn"));
			radiof = new JRadioButton(MessageBundle.getMessage("angal.common.female.btn"));
			jSexPanel.add(getJSexLabelPanel(), null);
			jSexPanel.add(radiom, radiom.getName());
			if (!insert) {
				if (patient.getSex() == 'F') {
					radiof.setSelected(true);
				} else {
					radiom.setSelected(true);
				}
			}
			sexGroup.add(radiom);
			sexGroup.add(radiof);
			jSexPanel.add(radiof);

		}
		return jSexPanel;
	}

	/**
	 * This method initializes jAddressPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJAddressLabelPanel() {
		if (jAddressLabelPanel == null) {
			JLabel jAddressLabel = new JLabel(MessageBundle.getMessage("angal.common.address.txt"));
			jAddressLabelPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			jAddressLabelPanel.add(jAddressLabel, BorderLayout.EAST);
		}
		return jAddressLabelPanel;
	}

	/**
	 * This method initializes jTaxCodeLabelPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJTaxCodeLabelPanel() {
		if (jTaxCodeLabelPanel == null) {
			JLabel jTaxCodeLabel = new JLabel(MessageBundle.getMessage("angal.patient.taxcode"));
			jTaxCodeLabelPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			jTaxCodeLabelPanel.add(jTaxCodeLabel, BorderLayout.EAST);
		}
		return jTaxCodeLabelPanel;
	}

	/**
	 * This method initializes jAddressTextField
	 *
	 * @return javax.swing.JTextField
	 */
	private JTextField getJAddressTextField() {
		if (jAddressTextField == null) {
			jAddressTextField = new JTextField(15);
			if (!insert) {
				jAddressTextField.setText(patient.getAddress());
			}
		}
		return jAddressTextField;
	}

	/**
	 * This method initializes jTaxCodeTextField
	 *
	 * @return javax.swing.JTextField
	 */
	private JTextField getJTaxCodeTextField() {
		if (jTaxCodeTextField == null) {
			jTaxCodeTextField = new JTextField(15);
			if (!insert) {
				jTaxCodeTextField.setText(patient.getTaxCode());
			}
		}
		return jTaxCodeTextField;
	}

	/**
	 * This method initializes jCityLabelPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJCityLabelPanel() {
		if (jCityLabelPanel == null) {
			JLabel jCityLabel = new JLabel(MessageBundle.getMessage("angal.common.city.txt"));
			jCityLabelPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			jCityLabelPanel.add(jCityLabel, BorderLayout.EAST);
		}
		return jCityLabelPanel;
	}

	/**
	 * This method initializes jCityTextField
	 *
	 * @return javax.swing.JTextField
	 */
	private JTextField getJCityTextField() {
		if (jCityTextField == null) {
			jCityTextField = new JTextField(15);
			if (!insert) {
				jCityTextField.setText(patient.getCity());
			}
		}
		return jCityTextField;
	}

	/**
	 * This method initializes jTelPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJTelPanel() {
		if (jTelephoneLabelPanel == null) {
			JLabel jTelephoneLabel = new JLabel(MessageBundle.getMessage("angal.common.telephone.txt"));
			jTelephoneLabelPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			jTelephoneLabelPanel.add(jTelephoneLabel, BorderLayout.EAST);
			jTelephoneLabel.setToolTipText(MessageBundle.getMessage("angal.patient.phone.format.tooltip"));
		}
		return jTelephoneLabelPanel;
	}

	/**
	 * This method initializes jBirthPlaceLabelPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJBirthPlaceLabelPanel() {
		if (jBirthPlaceLabelPanel == null) {
			JLabel jBirthPlaceLabel = new JLabel(MessageBundle.getMessage("angal.patient.birthplace.label"));
			jBirthPlaceLabelPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			jBirthPlaceLabelPanel.add(jBirthPlaceLabel, BorderLayout.EAST);
		}
		return jBirthPlaceLabelPanel;
	}

	/**
	 * This method initializes jBirthPlaceTextField
	 *
	 * @return javax.swing.JTextField
	 */
	private JTextField getJBirthPlaceTextField() {
		if (jBirthPlaceTextField == null) {
			jBirthPlaceTextField = new JTextField(15);
			if (!insert) {
				jBirthPlaceTextField.setText(patient.getBirthPlace() != null ? patient.getBirthPlace() : "");
			}
		}
		return jBirthPlaceTextField;
	}

	/**
	 * This method initializes jBirthPlaceFieldPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJBirthPlaceFieldPanel() {
		if (jBirthPlaceFieldPanel == null) {
			jBirthPlaceFieldPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			jBirthPlaceFieldPanel.add(getJBirthPlaceTextField());
		}
		return jBirthPlaceFieldPanel;
	}

	/**
	 * This method initializes jBirthPlace
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJBirthPlace() {
		if (jBirthPlace == null) {
			jBirthPlace = new JPanel();
			jBirthPlace.setLayout(new BorderLayout());
			jBirthPlace.add(getJBirthPlaceLabelPanel(), BorderLayout.WEST);
			jBirthPlace.add(getJBirthPlaceFieldPanel(), BorderLayout.EAST);
		}
		return jBirthPlace;
	}

	/**
	 * This method initializes jNextKinLabelPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJNextKinLabelPanel() {
		if (jNextKinLabelPanel == null) {
			JLabel jNextKinLabel = new JLabel(MessageBundle.getMessage("angal.patient.nextkin"));
			jNextKinLabelPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			jNextKinLabelPanel.add(jNextKinLabel, BorderLayout.EAST);
		}
		return jNextKinLabelPanel;
	}

	/**
	 * This method initializes jNextKinTextField
	 *
	 * @return javax.swing.JTextField
	 */
	private JTextField getJNextKinTextField() {
		if (jNextKinTextField == null) {
			jNextKinTextField = new JTextField(15);
			if (!insert) {
				jNextKinTextField.setText(patient.getNextKin());
			}
		}
		return jNextKinTextField;
	}

	/**
	 * This method initializes jBloodTypePanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJBloodTypePanel() {
		if (jBloodTypePanel == null) {
			jBloodTypePanel = new JPanel();
			jBloodTypePanel = setMyBorder(jBloodTypePanel, MessageBundle.getMessage("angal.patient.bloodtype"));
			String[] bloodTypes = { MessageBundle.getMessage("angal.patient.bloodtype.unknown"), "0+", "A+", "B+", "AB+", "0-", "A-", "B-", "AB-" };
			jBloodTypeComboBox = new JComboBox(bloodTypes);
			jBloodTypePanel.add(jBloodTypeComboBox);

			if (!insert) {
				jBloodTypeComboBox.setSelectedItem(patient.getBloodType());
			}
		}
		return jBloodTypePanel;
	}

	/**
	 * This method initializes jMaritalPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJMaritalPanel() {
		if (jMaritalPanel == null) {
			jMaritalPanel = new JPanel();
			jMaritalPanel = setMyBorder(jMaritalPanel, MessageBundle.getMessage("angal.patient.maritalstatus"));
			jMaritalStatusComboBox = new JComboBox(patientBrowserManager.getMaritalList());
			jMaritalPanel.add(jMaritalStatusComboBox);

			if (!insert) {
				jMaritalStatusComboBox.setSelectedItem(patientBrowserManager.getMaritalTranslated(patient.getMaritalStatus()));
			}
		}
		return jMaritalPanel;
	}

	/**
	 * This method initializes jFirstNameLabel
	 *
	 * @return javax.swing.JLabel
	 */
	private JLabel getJFirstNameLabel() {
		if (jFirstNameLabel == null) {
			jFirstNameLabel = new JLabel(MessageBundle.getMessage("angal.patient.firstname"));
		}
		return jFirstNameLabel;
	}

	/**
	 * This method initializes jSecondNameLabel
	 *
	 * @return javax.swing.JLabel
	 */
	private JLabel getJSecondNameLabel() {
		if (jSecondNameLabel == null) {
			jSecondNameLabel = new JLabel(MessageBundle.getMessage("angal.patient.secondname"));
		}
		return jSecondNameLabel;
	}

	/**
	 * This method initializes jFirstNameLabelPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJFirstNamePanel() {
		if (jFirstNameLabelPanel == null) {
			jFirstNameLabelPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			jFirstNameLabelPanel.add(getJFirstNameLabel(), BorderLayout.EAST);
		}
		return jFirstNameLabelPanel;
	}

	/**
	 * This method initializes jAnagraphPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJAnagraphPanel() {
		if (jAnagraphPanel == null) {
			jAnagraphPanel = new JPanel();
			jAnagraphPanel.setLayout(new BoxLayout(jAnagraphPanel, BoxLayout.Y_AXIS));
			jAnagraphPanel = setMyBorder(jAnagraphPanel, "");
			jAnagraphPanel.add(getJFirstName(), null);
			jAnagraphPanel.add(getJSecondName(), null);
			jAnagraphPanel.add(getJTaxCodePanel(), null);
			jAnagraphPanel.add(getJAgeType(), null);
			jAnagraphPanel.add(getSexPanel(), null);
			jAnagraphPanel.add(getJAddressPanel(), null);
			jAnagraphPanel.add(getJCity(), null);
			jAnagraphPanel.add(getJBirthPlace(), null);
			jAnagraphPanel.add(getJNextKin(), null);
			jAnagraphPanel.add(getJParentsResidencePanel(), null);
			if (GeneralData.BLAMAFIELDENABLED) {
				jAnagraphPanel.add(getJBlamaPanel(), null);
			}
			jAnagraphPanel.add(getJCountryPanel(), null);
			jAnagraphPanel.add(getJTelephone(), null);
			jAnagraphPanel.add(getJNumberOfChildrenPanel(), null);
			jAnagraphPanel.add(getJGeographicPositionPanel(), null);
			jAnagraphPanel.add(getJTransportMeansPanel(), null);
			jAnagraphPanel.add(getJLabelRequiredFields(), null);
		}
		return jAnagraphPanel;
	}

	private JLabel getJLabelRequiredFields() {
		if (labelRequiredFields == null) {
			labelRequiredFields = new JLabel(MessageBundle.getMessage("angal.patient.indicatesrequiredfields"));
			labelRequiredFields.setAlignmentX(Component.CENTER_ALIGNMENT);
		}
		return labelRequiredFields;
	}

	/**
	 * This method initializes jSexLabelPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJSexLabelPanel() {
		if (jSexLabelPanel == null) {
			JLabel jSexLabel = new JLabel(MessageBundle.getMessage("angal.patient.sexstar"));
			jSexLabelPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			jSexLabelPanel.add(jSexLabel, BorderLayout.EAST);
		}
		return jSexLabelPanel;
	}

	/**
	 * This method initializes jSecondNameFieldPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJSecondNamePanel1() {
		if (jSecondNameFieldPanel == null) {
			jSecondNameFieldPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			jSecondNameFieldPanel.add(getJSecondNameTextField(), null);
		}
		return jSecondNameFieldPanel;
	}

	/**
	 * This method initializes jFirstName
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJFirstName() {
		if (jFirstName == null) {
			jFirstName = new JPanel();
			jFirstName.setLayout(new BorderLayout());
			jFirstName.add(getJFirstNamePanel(), BorderLayout.WEST);
			jFirstName.add(getJFirstNameFieldPanel(), BorderLayout.EAST);
		}
		return jFirstName;
	}

	/**
	 * This method initializes jFirstNameFieldPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJFirstNameFieldPanel() {
		if (jFirstNameFieldPanel == null) {
			jFirstNameFieldPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			jFirstNameFieldPanel.add(getJFirstNameTextField(), null);
		}
		return jFirstNameFieldPanel;
	}

	/**
	 * This method initializes jSecondName
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJSecondName() {
		if (jSecondName == null) {
			jSecondName = new JPanel();
			jSecondName.setLayout(new BorderLayout());
			jSecondName.add(getJSecondNamePanel(), BorderLayout.WEST);
			jSecondName.add(getJSecondNamePanel1(), BorderLayout.EAST);
		}
		return jSecondName;
	}

	/**
	 * This method initializes jAgeType
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJAgeType() {
		if (jAgeType == null) {
			jAgeType = new JPanel();
			jAgeType = setMyBorder(jAgeType, MessageBundle.getMessage("angal.patient.agestar"));
			jAgeType.setLayout(new BorderLayout());
			jAgeType.add(getJAgeTypeButtonGroup(), BorderLayout.NORTH);
			jAgeType.add(getJAgeTypeSelection(), BorderLayout.CENTER);
			jAgeType.setPreferredSize(new Dimension(100, 100));
		}
		return jAgeType;
	}

	/**
	 * This method initializes jAgeTypeButtonGroup
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJAgeTypeButtonGroup() {
		if (jAgeTypeButtonGroup == null) {
			jAgeTypeButtonGroup = new JPanel();
			ButtonGroup ageTypeGroup = new ButtonGroup();
			ageTypeGroup.add(getJAgeTypeAge());
			ageTypeGroup.add(getJAgeTypeDescription());
			ageTypeGroup.add(getJAgeTypeBirthDate());
			jAgeTypeButtonGroup.setLayout(new BorderLayout());
			jAgeTypeButtonGroup.add(getJAgeTypeAge(), BorderLayout.WEST);
			jAgeTypeButtonGroup.add(getJAgeTypeDescription(), BorderLayout.EAST);
			jAgeTypeButtonGroup.add(getJAgeTypeBirthDatePanel(), BorderLayout.CENTER);

			ActionListener sliceActionListener = actionEvent -> {
				jAgeType.remove(jAgeTypeSelection);
				jAgeType.add(getJAgeTypeSelection());
				jAgeType.validate();
				jAgeType.repaint();
			};

			if (!insert) {
				SwingUtilities.invokeLater(() -> restoreAgeTypeSelection());
			} else {
				jAgeTypeAge.setSelected(true);
			}

			jAgeTypeAge.addActionListener(sliceActionListener);
			jAgeTypeDescription.addActionListener(sliceActionListener);
			jAgeTypeBirthDate.addActionListener(sliceActionListener);
		}
		return jAgeTypeButtonGroup;
	}

	/**
	 * This method initializes ageType & ageTypeMonths
	 */
	private void parseAgeType() {

		if (patient.getAgetype().compareTo("") != 0) {
			StringTokenizer token = new StringTokenizer(patient.getAgetype(), "/");
			String token1 = token.nextToken();
			String t1 = token1.substring(1, 2);
			ageType = Integer.parseInt(t1);

			if (token.hasMoreTokens()) {

				String token2 = token.nextToken();
				int t2 = Integer.parseInt(token2);
				ageTypeMonths = t2;
			} else {
				ageTypeMonths = 0;
			}
		} else {
			ageType = -1;
		}
	}

	/**
	 * This method initializes jAgeTypeSelection
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJAgeTypeSelection() {
		if (jAgeTypeAge.isSelected()) {
			jAgeTypeSelection = getJAge();
		} else if (jAgeTypeBirthDate.isSelected()) {
			jAgeTypeSelection = getJBirthDate();
		} else {
			jAgeTypeSelection = getJAgeDescription();
		}
		return jAgeTypeSelection;
	}

	/**
	 * This method initializes jAgeType_Age
	 *
	 * @return javax.swing.JRadioButton
	 */
	private JRadioButton getJAgeTypeAge() {
		if (jAgeTypeAge == null) {
			jAgeTypeAge = new JRadioButton(MessageBundle.getMessage("angal.patient.modeage.btn"));
			jAgeTypeAge.setFocusable(false);
		}
		return jAgeTypeAge;
	}

	/**
	 * This method initializes jAgeType_BirthDate
	 *
	 * @return javax.swing.JRadioButton
	 */
	private JRadioButton getJAgeTypeBirthDate() {
		if (jAgeTypeBirthDate == null) {
			jAgeTypeBirthDate = new JRadioButton(MessageBundle.getMessage("angal.patient.modebdate.btn"));
			jAgeTypeBirthDate.setFocusable(false);
		}
		return jAgeTypeBirthDate;
	}

	/**
	 * This method initializes jAgeType_Description
	 *
	 * @return javax.swing.JRadioButton
	 */
	private JRadioButton getJAgeTypeDescription() {
		if (jAgeTypeDescription == null) {
			jAgeTypeDescription = new JRadioButton(MessageBundle.getMessage("angal.patient.modedescription.btn"));
			jAgeTypeDescription.setFocusable(false);
		}
		return jAgeTypeDescription;
	}

	/**
	 * This method initializes jAgeType_BirthDatePanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJAgeTypeBirthDatePanel() {
		if (jAgeTypeBirthDatePanel == null) {
			jAgeTypeBirthDatePanel = new JPanel();
			jAgeTypeBirthDatePanel.add(getJAgeTypeBirthDate(), null);
		}
		return jAgeTypeBirthDatePanel;
	}

	/**
	 * This method initializes jAgeDesc
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJAgeDescription() {
		if (jAgeDesc == null) {
			jAgeDesc = new JPanel();
			jAgeDesc.add(getJAgeDescPanel());
		}
		return jAgeDesc;
	}

	/**
	 * This method initializes jAgeMonthsPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJAgeMonthsPanel() {
		if (jAgeMonthsPanel == null) {
			jAgeMonthsPanel = new JPanel();
			jAgeMonthsLabel = new JLabel(MessageBundle.getMessage("angal.common.months.txt"));

			String[] months = { "0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13", "14", "15", "16", "17", "18", "19", "20", "21", "22",
					"23" };
			jAgeMonthsComboBox = new JComboBox(months);
		}

		jAgeMonthsPanel.add(jAgeMonthsComboBox);
		jAgeMonthsPanel.add(jAgeMonthsLabel);

		if (!insert && ageType == 1) {

			jAgeMonthsComboBox.setSelectedIndex(ageTypeMonths);

		}
		return jAgeMonthsPanel;
	}

	/**
	 * This method initializes jAgeDescPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJAgeDescPanel() {
		if (jAgeDescPanel == null) {
			jAgeDescPanel = new JPanel();

			jAgeDescComboBox = new JComboBox();

			List<AgeType> ageList;
			try {
				ageList = ageTypeBrowserManager.getAgeType();
			} catch (OHServiceException e) {
				ageList = new ArrayList<>();
				OHServiceExceptionUtil.showMessages(e);
			}
			jAgeDescComboBox.addItem("");
			for (AgeType ag : ageList) {
				jAgeDescComboBox.addItem(MessageBundle.getMessage(ag.getDescription()));
			}

			jAgeDescPanel.add(jAgeDescComboBox);
			jAgeDescPanel.add(getJAgeMonthsPanel());
			jAgeMonthsComboBox.setEnabled(false);

			jAgeDescComboBox.addActionListener(actionEvent -> {
				if (jAgeDescComboBox.getSelectedItem().toString().compareTo(MessageBundle.getMessage("angal.agetype.newborn.txt")) == 0) {
					jAgeMonthsComboBox.setEnabled(true);
				} else {
					jAgeMonthsComboBox.setEnabled(false);
				}
			});

			if (!insert) {
				SwingUtilities.invokeLater(() -> restoreAgeTypeSelection());
			}

		}
		return jAgeDescPanel;
	}

	/**
	 * This method initializes jAge
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJAge() {
		if (jAge == null) {
			jAge = new JPanel();
			jAge.add(new JLabel(MessageBundle.getMessage("angal.common.years.txt")));
			jAge.add(getJAgeFieldYears());
			jAge.add(new JLabel(MessageBundle.getMessage("angal.common.months.txt")));
			jAge.add(getJAgeFieldMonths());
			jAge.add(new JLabel(MessageBundle.getMessage("angal.common.days.txt")));
			jAge.add(getJAgeFieldDays());
		}
		return jAge;
	}

	/**
	 * This method initializes jAddressFieldPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJAddressFieldPanel() {
		if (jAddressFieldPanel == null) {
			jAddressFieldPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			jAddressFieldPanel.add(getJAddressTextField(), null);
		}
		return jAddressFieldPanel;
	}

	private JTextField getJAgeFieldYears() {
		if (jAgeYears == null) {
			jAgeYears = new JTextField("0", 3);
			jAgeYears.addFocusListener(new FocusListener() {

				@Override
				public void focusLost(FocusEvent e) {
				}

				@Override
				public void focusGained(FocusEvent e) {
					JTextField thisField = (JTextField) e.getSource();
					thisField.setSelectionStart(0);
					thisField.setSelectionEnd(thisField.getText().length());
				}
			});
			if (!insert) {
				jAgeYears.setText(String.valueOf(years));
			}
		}
		return jAgeYears;
	}

	private JTextField getJAgeFieldMonths() {
		if (jAgeMonths == null) {
			jAgeMonths = new JTextField("0", 3);
			jAgeMonths.addFocusListener(new FocusListener() {

				@Override
				public void focusLost(FocusEvent e) {
				}

				@Override
				public void focusGained(FocusEvent e) {
					JTextField thisField = (JTextField) e.getSource();
					thisField.setSelectionStart(0);
					thisField.setSelectionEnd(thisField.getText().length());
				}
			});
			if (!insert) {
				jAgeMonths.setText(String.valueOf(months));
			}
		}
		return jAgeMonths;
	}

	private JTextField getJAgeFieldDays() {
		if (jAgeDays == null) {
			jAgeDays = new JTextField("0", 3);
			jAgeDays.addFocusListener(new FocusListener() {

				@Override
				public void focusLost(FocusEvent e) {
				}

				@Override
				public void focusGained(FocusEvent e) {
					JTextField thisField = (JTextField) e.getSource();
					thisField.setSelectionStart(0);
					thisField.setSelectionEnd(thisField.getText().length());
				}
			});
			if (!insert) {
				jAgeDays.setText(String.valueOf(days));
			}
		}
		return jAgeDays;
	}

	/**
	 * This method initializes jTaxCodeFieldPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJTaxCodeFieldPanel() {
		if (jTaxCodeFieldPanel == null) {
			jTaxCodeFieldPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			jTaxCodeFieldPanel.add(getJTaxCodeTextField(), null);
		}
		return jTaxCodeFieldPanel;
	}

	/**
	 * This method initializes jCityFieldPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJCityFieldPanel() {
		if (jCityFieldPanel == null) {
			jCityFieldPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			jCityFieldPanel.add(getJCityTextField(), null);
		}
		return jCityFieldPanel;
	}

	/**
	 * This method initializes jNextKinFieldPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJNextKinFieldPanel() {
		if (jNextKinFieldPanel == null) {
			jNextKinFieldPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			jNextKinFieldPanel.add(getJNextKinTextField(), null);
		}
		return jNextKinFieldPanel;
	}

	/**
	 * This method initializes jAddressPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJAddressPanel() {
		if (jAddress == null) {
			jAddress = new JPanel();
			jAddress.setLayout(new BorderLayout());
			jAddress.add(getJAddressLabelPanel(), BorderLayout.WEST);
			jAddress.add(getJAddressFieldPanel(), BorderLayout.EAST);

		}
		return jAddress;
	}

	/**
	 * This method initializes jTaxCodePanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJTaxCodePanel() {
		if (jTaxCodePanel == null) {
			jTaxCodePanel = new JPanel();
			jTaxCodePanel.setLayout(new BorderLayout());
			jTaxCodePanel.add(getJTaxCodeLabelPanel(), BorderLayout.WEST);
			jTaxCodePanel.add(getJTaxCodeFieldPanel(), BorderLayout.EAST);

		}
		return jTaxCodePanel;
	}

	/**
	 * This method initializes jCity
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJCity() {
		if (jCity == null) {
			jCity = new JPanel();
			jCity.setLayout(new BorderLayout());
			jCity.add(getJCityLabelPanel(), BorderLayout.WEST);
			jCity.add(getJCityFieldPanel(), BorderLayout.EAST);
		}
		return jCity;
	}

	/**
	 * This method initializes jNextKin
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJNextKin() {
		if (jNextKin == null) {
			jNextKin = new JPanel();
			jNextKin.setLayout(new BorderLayout());
			jNextKin.add(getJNextKinLabelPanel(), BorderLayout.WEST);
			jNextKin.add(getJNextKinFieldPanel(), BorderLayout.EAST);
		}
		return jNextKin;
	}

	/**
	 * This method initializes jTelephone
	 * @return javax.swing.JPanel
	 */
	private JPanel getJTelephone() {
		if (jTelephone == null) {
			jTelephone = new JPanel();
			jTelephone.setLayout(new BorderLayout());
			jTelephone.add(getJTelPanel(), BorderLayout.WEST);

			JPanel phoneInputPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
			JPanel codePanel = new JPanel(new BorderLayout());

			jPhoneCodeTextField = new JTextField(5);
			jPhoneCodeTextField.setEditable(false);
			jPhoneCodeTextField.setBackground(UIManager.getColor("TextField.inactiveBackground"));
			jPhoneCodeTextField.setHorizontalAlignment(JTextField.CENTER);
			jPhoneCodeTextField.setText("+");

			codePanel.add(jPhoneCodeTextField, BorderLayout.CENTER);

			jLocalNumberTextField = new JTextField(12);
			jLocalNumberTextField.setToolTipText(MessageBundle.getMessage("angal.patient.phone.local.tooltip"));

			phoneInputPanel.add(codePanel);
			phoneInputPanel.add(jLocalNumberTextField);

			jTelephone.add(phoneInputPanel, BorderLayout.EAST);
		}
		return jTelephone;
	}

	/**
	 * This method initializes jDataContainPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJDataContainPanel() {
		if (jDataContainPanel == null) {
			jDataContainPanel = new JPanel();
			if (!insert) {
				StringBuilder title = new StringBuilder(patient.getName()).append(" (").append(MessageBundle.getMessage("angal.common.code.txt")).append(": ")
						.append(patient.getCode()).append(')');
				jDataContainPanel = setMyBorderCenter(jDataContainPanel, title.toString());
			} else {
				jDataContainPanel = setMyBorderCenter(jDataContainPanel, MessageBundle.getMessage("angal.patient.insertdataofnewpatient"));
			}
			jDataContainPanel.setLayout(new BorderLayout());
			jDataContainPanel.add(getJAnagraphPanel(), BorderLayout.CENTER);
			jDataContainPanel.add(getJExtensionContent(), BorderLayout.EAST);
		}
		return jDataContainPanel;
	}

	/**
	 * This method initializes jProfessionPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJProfessionPanel() {
		if (jProfessionPanel == null) {
			jProfessionPanel = new JPanel();
			jProfessionPanel = setMyBorder(jProfessionPanel, MessageBundle.getMessage("angal.patient.profession"));
			jProfessionComboBox = new JComboBox(patientBrowserManager.getProfessionList());
			jProfessionPanel.add(jProfessionComboBox);

			if (!insert) {
				jProfessionComboBox.setSelectedItem(patientBrowserManager.getProfessionTranslated(patient.getProfession()));
			}
		}
		return jProfessionPanel;
	}

	/**
	 * This method initializes jFatherPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJFatherPanel() {
		if (jFatherPanel == null) {
			jFatherPanel = new JPanel();
			jFatherPanel.setLayout(new BorderLayout());
			JPanel jFatherNamePanel = new JPanel();
			jFatherNamePanel.add(getJFatherNameTextField());
			ButtonGroup fatherGroup = new ButtonGroup();
			fatherGroup.add(getJFatherDead());
			fatherGroup.add(getJFatherAlive());
			fatherGroup.add(getJFatherUnknown());
			jFatherPanel = setMyBorder(jFatherPanel, MessageBundle.getMessage("angal.patient.fathername"));
			jFatherPanel.add(jFatherNamePanel, BorderLayout.NORTH);
			jFatherPanel.add(getJFatherOptions(), BorderLayout.CENTER);
			if (!insert) {
				switch (patient.getFather()) {
					case 'D':
						getJFatherDead().setSelected(true);
						break;
					case 'A':
						getJFatherAlive().setSelected(true);
						break;
					default:
						break;
				}
			}

		}
		return jFatherPanel;
	}

	private JPanel getJFatherOptions() {
		if (jFatherPanelOptions == null) {
			jFatherPanelOptions = new JPanel();
			jFatherPanelOptions.add(getJFatherDead());
			jFatherPanelOptions.add(getJFatherUnknown());
			jFatherPanelOptions.add(getJFatherAlivePanel());
		}
		return jFatherPanelOptions;
	}

	/**
	 * This method initializes jFatherDeadRadioButton
	 *
	 * @return javax.swing.JRadioButton
	 */
	private JRadioButton getJFatherDead() {
		if (jFatherDead == null) {
			jFatherDead = new JRadioButton(MessageBundle.getMessage("angal.patient.dead.btn"));
		}
		return jFatherDead;
	}

	/**
	 * This method initializes jFatherAliveRadioButton
	 *
	 * @return javax.swing.JRadioButton
	 */
	private JRadioButton getJFatherAlive() {
		if (jFatherAlive == null) {
			jFatherAlive = new JRadioButton(MessageBundle.getMessage("angal.patient.alive.btn"));
		}
		return jFatherAlive;
	}

	/**
	 * This method initializes jFather_Unknown radio button
	 *
	 * @return javax.swing.JRadioButton
	 */
	private JRadioButton getJFatherUnknown() {
		if (jFatherUnknown == null) {
			jFatherUnknown = new JRadioButton(MessageBundle.getMessage("angal.patient.unknown.btn"));
			jFatherUnknown.setSelected(true);
		}
		return jFatherUnknown;
	}

	/**
	 * This method initializes jMotherPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJMotherPanel() {
		if (jMotherPanel == null) {
			jMotherPanel = new JPanel();
			jMotherPanel = setMyBorder(jMotherPanel, MessageBundle.getMessage("angal.patient.mothername"));

			jMotherPanel.setLayout(new BorderLayout());
			JPanel jMotherNamePanel = new JPanel();
			jMotherNamePanel.add(getJMotherNameTextField());
			jMotherPanel.add(jMotherNamePanel, BorderLayout.NORTH);
			jMotherPanel.add(getJMotherOptions(), BorderLayout.CENTER);
			ButtonGroup motherGroup = new ButtonGroup();
			motherGroup.add(getJMotherDead());
			motherGroup.add(getJMotherAlive());
			motherGroup.add(getJMotherUnknown());
			if (!insert) {
				switch (patient.getMother()) {
					case 'D':
						getJMotherDead().setSelected(true);
						break;
					case 'A':
						getJMotherAlive().setSelected(true);
						break;
					default:
						break;
				}
			}
		}
		return jMotherPanel;
	}

	private JPanel getJMotherOptions() {
		if (jMotherOptions == null) {
			jMotherOptions = new JPanel();
			jMotherOptions.add(getJMotherDead(), BorderLayout.WEST);
			jMotherOptions.add(getJMotherUnknown(), BorderLayout.EAST);
			jMotherOptions.add(getJMotherAlivePanel(), BorderLayout.CENTER);
		}
		return jMotherOptions;
	}

	/**
	 * This method initializes jMotherDeadRadioButton
	 *
	 * @return javax.swing.JRadioButton
	 */
	private JRadioButton getJMotherDead() {
		if (jMotherDead == null) {
			jMotherDead = new JRadioButton(MessageBundle.getMessage("angal.patient.dead.btn"));
		}
		return jMotherDead;
	}

	/**
	 * This method initializes jMotherAliveRadioButton
	 *
	 * @return javax.swing.JRadioButton
	 */
	private JRadioButton getJMotherAlive() {
		if (jMotherAlive == null) {
			jMotherAlive = new JRadioButton(MessageBundle.getMessage("angal.patient.alive.btn"));
		}
		return jMotherAlive;
	}

	/**
	 * This method initializes jMotherUnknownRadioButton
	 *
	 * @return javax.swing.JRadioButton
	 */
	private JRadioButton getJMotherUnknown() {
		if (jMotherUnknown == null) {
			jMotherUnknown = new JRadioButton(MessageBundle.getMessage("angal.patient.unknown.btn"));
			jMotherUnknown.setSelected(true);
		}
		return jMotherUnknown;
	}

	/**
	 * This method initializes jInsurancePanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJInsurancePanel() {
		if (jInsurancePanel == null) {
			jInsurancePanel = new JPanel(new BorderLayout());
			jInsurancePanel = setMyBorder(jInsurancePanel, MessageBundle.getMessage("angal.patient.hasinsurance"));

			JPanel groupPanel = new JPanel();
			groupPanel.add(getJInsuranceYes());
			groupPanel.add(getJInsuranceNoPanel());
			groupPanel.add(getJInsuranceUnknown());

			ButtonGroup insuranceGroup = new ButtonGroup();
			insuranceGroup.add(getJInsuranceYes());
			insuranceGroup.add(getJInsuranceNo());
			insuranceGroup.add(getJInsuranceUnknown());
			if (!insert) {
				switch (patient.getHasInsurance()) {
					case 'Y':
						getJInsuranceYes().setSelected(true);
						break;
					case 'N':
						getJInsuranceNo().setSelected(true);
						break;
					default:
						break;
				}
			}
			jInsurancePanel.add(groupPanel, BorderLayout.CENTER);
		}
		return jInsurancePanel;
	}

	/**
	 * This method initializes jInsuranceYesRadioButton
	 *
	 * @return javax.swing.JRadioButton
	 */
	private JRadioButton getJInsuranceYes() {
		if (jInsuranceYes == null) {
			jInsuranceYes = new JRadioButton(MessageBundle.getMessage("angal.patient.hasinsuranceyes.btn"));
		}
		return jInsuranceYes;
	}

	/**
	 * This method initializes jInsuranceNoRadioButton
	 *
	 * @return javax.swing.JRadioButton
	 */
	private JRadioButton getJInsuranceNo() {
		if (jInsuranceNo == null) {
			jInsuranceNo = new JRadioButton(MessageBundle.getMessage("angal.patient.hasinsuranceno.btn"));
		}
		return jInsuranceNo;
	}

	/**
	 * This method initializes jInsuranceUnknownRadioButton
	 *
	 * @return javax.swing.JRadioButton
	 */
	private JRadioButton getJInsuranceUnknown() {
		if (jInsuranceUnknown == null) {
			jInsuranceUnknown = new JRadioButton(MessageBundle.getMessage("angal.patient.unknown.btn"));
			jInsuranceUnknown.setSelected(true);
		}
		return jInsuranceUnknown;
	}

	/**
	 * This method initializes jParentPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJParentPanel() {
		if (jParentPanel == null) {
			jParentPanel = new JPanel();
			ButtonGroup parentGroup = new ButtonGroup();
			parentGroup.add(getJParentYes());
			parentGroup.add(getJParentNo());
			parentGroup.add(getJParentUnknown());
			jParentPanel = setMyBorder(jParentPanel, MessageBundle.getMessage("angal.patient.parenttogether"));
			jParentPanel.add(getJParentYes());
			jParentPanel.add(getJPanelNoPanel());
			jParentPanel.add(getJParentUnknown());
			if (!insert) {
				switch (patient.getParentTogether()) {
					case 'Y':
						getJParentYes().setSelected(true);
						break;
					case 'N':
						getJParentNo().setSelected(true);
						break;
					default:
						break;
				}
			}
		}
		return jParentPanel;
	}

	/**
	 * This method initializes jParentYesRadioButton
	 *
	 * @return javax.swing.JRadioButton
	 */
	private JRadioButton getJParentYes() {
		if (jParentYes == null) {
			jParentYes = new JRadioButton(MessageBundle.getMessage("angal.patient.yes.btn"));
		}
		return jParentYes;
	}

	/**
	 * This method initializes jParentNoRadioButton
	 *
	 * @return javax.swing.JRadioButton
	 */
	private JRadioButton getJParentNo() {
		if (jParentNo == null) {
			jParentNo = new JRadioButton(MessageBundle.getMessage("angal.patient.no.btn"));
		}
		return jParentNo;
	}

	/**
	 * This method initializes jParentUnknownRadioButton
	 *
	 * @return javax.swing.JRadioButton
	 */
	private JRadioButton getJParentUnknown() {
		if (jParentUnknown == null) {
			jParentUnknown = new JRadioButton(MessageBundle.getMessage("angal.patient.unknown.btn"));
			jParentUnknown.setSelected(true);
		}
		return jParentUnknown;
	}

	/**
	 * This method initializes jExtensionContent
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJExtensionContent() {
		if (jExtensionContent == null) {
			jExtensionContent = new JPanel();
			jExtensionContent.setLayout(new BoxLayout(getJExtensionContent(), BoxLayout.Y_AXIS));
			jExtensionContent.add(getJBloodTypePanel(), null);
			jExtensionContent.add(getJMaritalPanel(), null);
			jExtensionContent.add(getJProfessionPanel(), null);
			jExtensionContent.add(getJFatherPanel(), null);
			jExtensionContent.add(getJMotherPanel(), null);
			jExtensionContent.add(getJParentPanel(), null);
			jExtensionContent.add(getJInsurancePanel(), null);
			jExtensionContent.add(getJAffiliatedPatientPanel(), null);
			jExtensionContent.add(getBillingPanel(), null);
		}
		return jExtensionContent;
	}

	/**
	 * Set a specific border+title to a panel
	 */
	private JPanel setMyBorder(JPanel c, String title) {
		Border b1 = BorderFactory.createLineBorder(Color.lightGray);
		Border b2 = BorderFactory.createTitledBorder(b1, title, TitledBorder.LEFT, TitledBorder.TOP);
		c.setBorder(b2);
		return c;
	}

	private JPanel setMyBorderCenter(JPanel c, String title) {
		Border b1 = BorderFactory.createLineBorder(Color.lightGray);
		Border b2 = BorderFactory.createTitledBorder(b1, title, TitledBorder.CENTER, TitledBorder.TOP);
		c.setBorder(b2);
		return c;
	}

	/**
	 * This method initializes jFatherAlivePanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJFatherAlivePanel() {
		if (jFatherAlivePanel == null) {
			jFatherAlivePanel = new JPanel();
			jFatherAlivePanel.add(getJFatherAlive(), null);
		}
		return jFatherAlivePanel;
	}

	/**
	 * This method initializes jMotherAlivePanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJMotherAlivePanel() {
		if (jMotherAlivePanel == null) {
			jMotherAlivePanel = new JPanel();
			jMotherAlivePanel.add(getJMotherAlive(), null);
		}
		return jMotherAlivePanel;
	}

	/**
	 * This method initializes jInsuranceNoPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJInsuranceNoPanel() {
		if (jInsuranceNoPanel == null) {
			jInsuranceNoPanel = new JPanel();
			jInsuranceNoPanel.add(getJInsuranceNo(), null);
		}
		return jInsuranceNoPanel;
	}

	/**
	 * This method initializes jParentNoPanel
	 *
	 * @return javax.swing.JPanel
	 */
	private JPanel getJPanelNoPanel() {
		if (jParentNoPanel == null) {
			jParentNoPanel = new JPanel();
			jParentNoPanel.add(getJParentNo(), null);
		}
		return jParentNoPanel;
	}

	/**
	 * This method initializes jNoteTextArea
	 *
	 * @return javax.swing.JPanel
	 */
	private JTextArea getJTextArea() {
		if (jNoteTextArea == null) {
			jNoteTextArea = new JTextArea();
			jNoteTextArea.setTabSize(4);
			jNoteTextArea.setAutoscrolls(true);
			jNoteTextArea.setLineWrap(true);
			if (!insert) {
				jNoteTextArea.setText(patient.getNote());
			}
		}
		return jNoteTextArea;
	}

	private JPanel getJRightPanel() {
		if (jRightPanel == null) {
			jRightPanel = new JPanel(new BorderLayout());

			try {
				PatientProfilePhoto photo = this.patientBrowserManager.retrievePatientProfilePhoto(patient);
				Image image = photo != null ? photo.getPhotoAsImage() : null;
				Image scaledImage = image != null ? ImageUtil.scaleImage(image, GeneralData.IMAGE_THUMBNAIL_MAX_WIDTH) : null;
				photoPanel = new PatientPhotoPanel(this, patient.getCode(), scaledImage);
			} catch (IOException ioException) {
				LOGGER.error(ioException.getMessage(), ioException);
			} catch (OHServiceException e) {
				OHServiceExceptionUtil.showMessages(e);
			}
			if (photoPanel != null) {
				jRightPanel.add(photoPanel, BorderLayout.NORTH);
			}

			JPanel verticalPanel = new JPanel();
			verticalPanel.setLayout(new BoxLayout(verticalPanel, BoxLayout.Y_AXIS));

			if (GeneralData.PARTNERSMODULEENABLED && !insert) {
				verticalPanel.add(getJPartnerPanel());
			}

			verticalPanel.add(getJNoteScrollPane());

			jRightPanel.add(verticalPanel, BorderLayout.CENTER);

			jRightPanel.add(getJPanelConsensus(), BorderLayout.SOUTH);
		}
		return jRightPanel;
	}

	private JPanel getJPanelConsensus() {
		try {
			if (patient != null && patient.getCode() != null) {
                var optionalConsensus =
                        patientConsensusManager
                                .getPatientConsensusByUserId(patient.getCode());

                if (optionalConsensus != null && optionalConsensus.isPresent()) {

                    consensus = optionalConsensus.get();

                } else {

                    consensus = new PatientConsensus();
                }
			} else {
				consensus = new PatientConsensus();
			}
		} catch (OHServiceException e) {
			consensus = new PatientConsensus();
			LOGGER.debug(e.getMessage());
		}
		JPanel panel = new JPanel();
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

		JCheckBox checkboxConsensus = new JCheckBox("<html><body style='width: 150px; padding-left: 10px;'>" +
				MessageBundle.getMessage("angal.patient.consensus.consensus.txt") +
				"</body></html>");
		checkboxConsensus.addActionListener(e -> consensus.setConsensusFlag(!consensus.isConsensusFlag()));
		checkboxConsensus.setSelected(consensus.isConsensusFlag());
		panel.add(checkboxConsensus);

		JCheckBox checkboxService = new JCheckBox("<html><body style='width: 150px; padding-left: 10px;'>" +
				MessageBundle.getMessage("angal.patient.consensus.service.txt") +
				"</body></html>");
		checkboxService.addActionListener(e -> consensus.setServiceFlag(!consensus.isServiceFlag()));
		checkboxService.setSelected(consensus.isServiceFlag());
		panel.add(checkboxService);

		panel.setBorder(
				BorderFactory.createCompoundBorder(
						BorderFactory.createTitledBorder(
								MessageBundle.getMessage("angal.patient.consensus.border")),
						BorderFactory.createEmptyBorder(5, 5, 5, 5)));

		return panel;
	}

	private JScrollPane getJNoteScrollPane() {
		if (jNoteScrollPane == null) {
			jNoteScrollPane = new JScrollPane(getJTextArea());
			jNoteScrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS);
			jNoteScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
			jNoteScrollPane.setPreferredSize(new Dimension(200, 200));
			jNoteScrollPane.setBorder(BorderFactory.createCompoundBorder(
					BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder(MessageBundle.getMessage("angal.patient.note")),
							BorderFactory.createEmptyBorder(5, 5, 5, 5)),
					jNoteScrollPane.getBorder()));
		}
		return jNoteScrollPane;
	}

	/**
	 * This method initializes jFatherNameTextField
	 *
	 * @return javax.swing.JTextField
	 */
	private JTextField getJFatherNameTextField() {
		if (jFatherNameTextField == null) {
			jFatherNameTextField = new JTextField(15);
			if (!insert) {
				jFatherNameTextField.setText(patient.getFatherName());
			}
		}
		return jFatherNameTextField;
	}

	/**
	 * This method initializes jMotherNameTextField
	 *
	 * @return javax.swing.JTextField
	 */
	private JTextField getJMotherNameTextField() {
		if (jMotherNameTextField == null) {
			jMotherNameTextField = new JTextField(15);
			if (!insert) {
				jMotherNameTextField.setText(patient.getMotherName());
			}
		}
		return jMotherNameTextField;
	}

	public void setPatientPhoto(BufferedImage photo) {
		if (photo != null) {
			PatientProfilePhoto patientProfilePhoto = new PatientProfilePhoto();
			patientProfilePhoto.setPhoto(ImageUtil.imageToByte(photo));
			patient.setPatientProfilePhoto(patientProfilePhoto);
		} else {
			patient.setPatientProfilePhoto(null);
		}
	}

    private JPanel getBillingPanel() {

        if (billingPanel != null) {
            return billingPanel;
        }

        billingPanel = new JPanel();
        billingPanel.setLayout(new BoxLayout(billingPanel, BoxLayout.Y_AXIS));
        billingPanel = setMyBorder(billingPanel, MessageBundle.getMessage("angal.patient.billing.txt"));

        addReductionSection();
        addPriceListSection();

        return billingPanel;
    }

    private JPanel centeredPanel(JComponent component) {
        var panel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        panel.add(component);
        return panel;
    }

    private void addReductionSection() {
        JPanel reductionPlanPanel = new JPanel(new BorderLayout(0, 4));
        reductionPlanPanel.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel reductionPlanLabel = new JLabel(MessageBundle.getMessage("angal.patient.reductionplan.label"));
        reductionPlanLabel.setHorizontalAlignment(JLabel.CENTER);
        reductionPlanPanel.add(reductionPlanLabel, BorderLayout.NORTH);

        if (!insert) {
            try {
                for (ReductionPlan plan : patientReductionPlanManager.getPatientReductionPlans(patient.getCode())) {
                    hospitalPlansModel.addElement(plan);
                }
            } catch (OHServiceException e) {
                OHServiceExceptionUtil.showMessages(e);
            }
        }

        javax.swing.JList<ReductionPlan> hospitalPlansList = new javax.swing.JList<>(hospitalPlansModel);
        hospitalPlansList.setVisibleRowCount(3);
        hospitalPlansList.setFocusable(false);
        hospitalPlansList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        hospitalPlansList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, false, false);
                if (value instanceof ReductionPlan plan) {
                    if (plan.isHospitalPlan()) {
                        setText(plan.getDescription());
                    } else if (plan.getPartner() != null) {
                        setText(plan.getDescription() + " (" + plan.getPartner().getName() + ")");
                    } else {
                        setText(plan.getDescription());
                    }
                }
                return this;
            }
        });
        JScrollPane scrollPane = new JScrollPane(hospitalPlansList);
        scrollPane.setPreferredSize(new Dimension(220, 65));
        scrollPane.setMaximumSize(new Dimension(240, 75));
        scrollPane.setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY));
        reductionPlanPanel.add(scrollPane, BorderLayout.CENTER);

        hospitalPlansButton = new JButton(MessageBundle.getMessage("angal.patient.choosereductionplans.btn"));
        hospitalPlansButton.setMargin(new Insets(3, 15, 3, 15));
        hospitalPlansButton.setPreferredSize(new Dimension(140, 25));
        hospitalPlansButton.addActionListener(e -> {
            try {
                Integer patientCode = insert ? null : patient.getCode();
                List<ReductionPlan> current = java.util.Collections.list(hospitalPlansModel.elements());

                // Default hospital plans
                List<ReductionPlan> available = new ArrayList<>(
                        patientReductionPlanManager.getAssignableHospitalPlans(patientCode).stream()
                                .filter(ReductionPlan::isHospitalPlan)
                                .toList()
                );

                // In edit mode: if patient has associated partner(s), include their reduction plans
                if (!insert && patient != null && patient.getPartners() != null) {
                    for (Partner partner : patient.getPartners()) {
                        List<ReductionPlan> partnerPlans = patientReductionPlanManager
                                .getAssignablePartnerPlans(partner.getCode(), patientCode);
                        available.addAll(partnerPlans);
                    }
                }

                // If patient has no partner associated (insert mode or edit mode with no partners),
                // ensure current contains only hospital plans
                if (insert || patient == null || patient.getPartners() == null || patient.getPartners().isEmpty()) {
                    current = current.stream().filter(ReductionPlan::isHospitalPlan).toList();
                }

                List<ReductionPlan> chosen = ReductionPlanChooser.choose(this,
                        MessageBundle.getMessage("angal.patient.reductionplan.label"),
                        available, current, patientReductionPlanManager);
                if (chosen != null) {
                    hospitalPlansModel.clear();
                    chosen.forEach(hospitalPlansModel::addElement);
                }
            } catch (OHServiceException ex) {
                OHServiceExceptionUtil.showMessages(ex);
            }
        });
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 3));
        buttonPanel.add(hospitalPlansButton);
        reductionPlanPanel.add(buttonPanel, BorderLayout.SOUTH);
        billingPanel.add(centeredPanel(reductionPlanPanel));
    }

    /**
     * Saves the reduction plans (hospital plans and partner plans) chosen in the billing panel (the patient must be saved).
     */
    private void saveHospitalPlans() {
        try {
            List<ReductionPlan> allChosenPlans = java.util.Collections.list(hospitalPlansModel.elements());
            List<ReductionPlan> hospitalPlans = allChosenPlans.stream()
                    .filter(ReductionPlan::isHospitalPlan)
                    .toList();
            patientReductionPlanManager.setPatientHospitalPlans(patient, hospitalPlans);

            if (!insert && patient != null && patient.getPartners() != null) {
                for (Partner partner : patient.getPartners()) {
                    List<ReductionPlan> partnerPlans = allChosenPlans.stream()
                            .filter(p -> p.getPartner() != null && partner.getCode().equals(p.getPartner().getCode()))
                            .toList();
                    patientReductionPlanManager.setPatientPartnerPlans(patient, partner, partnerPlans);
                }
            }
        } catch (OHServiceException e) {
            OHServiceExceptionUtil.showMessages(e);
        }
    }

    private void addPriceListSection() {
        JLabel priceListLabel = new JLabel(MessageBundle.getMessage("angal.patient.pricelist.label"));

        billingPanel.add(centeredPanel(priceListLabel));

        priceListComboBox = new JComboBox<>();

        PriceList emptyPriceList = new PriceList();
        emptyPriceList.setId(0);
        emptyPriceList.setDescription(MessageBundle.getMessage("angal.patient.selectapricelist.msg"));

        priceListComboBox.addItem(emptyPriceList);

        try {
            List<PriceList> priceLists = priceListManager.getLists();

            for (PriceList priceList : priceLists) {
                priceListComboBox.addItem(priceList);
            }
        } catch (OHServiceException e) {
            throw new RuntimeException(e);
        }

        if (!insert && patient.getPriceList() != null) {
            priceListComboBox.setSelectedItem(patient.getPriceList());
        } else {
            priceListComboBox.setSelectedIndex(0);
        }

        priceListComboBox.setPreferredSize(new Dimension(220, 25));
        billingPanel.add(centeredPanel(priceListComboBox));
    }

	/**
	 * Restores the age category in the interface during editing
	 */
	private void restoreAgeTypeSelection() {
		if (jAgeDescComboBox == null) {
			System.err.println("jAgeDescComboBox is null, cannot restore age type");
			return;
		}

		String agetype = patient.getAgetype();

		if ("A".equals(agetype)) {
			jAgeTypeAge.setSelected(true);
			if (patient.getBirthDate() != null) {
				Period p = Period.between(patient.getBirthDate(), LocalDate.now());
				getJAgeFieldYears().setText(String.valueOf(p.getYears()));
				getJAgeFieldMonths().setText(String.valueOf(p.getMonths()));
				getJAgeFieldDays().setText(String.valueOf(p.getDays()));
			} else {
				getJAgeFieldYears().setText(String.valueOf(patient.getAge()));
				getJAgeFieldMonths().setText("0");
				getJAgeFieldDays().setText("0");
			}
			refreshAgeTypePanel();

		} else if ("B".equals(agetype)) {
			jAgeTypeBirthDate.setSelected(true);
			if (patient.getBirthDate() != null) {
				birthDate = patient.getBirthDate();
				calcAge(birthDate);
			}
			refreshAgeTypePanel();

		} else if (agetype != null && !agetype.isEmpty()) {
			jAgeTypeDescription.setSelected(true);

			if (agetype.contains("/")) {
				String[] parts = agetype.split("/");
				if (parts.length == 2) {
					String label = parts[0];
					String monthsStr = parts[1];

					for (int i = 0; i < jAgeDescComboBox.getItemCount(); i++) {
						if (jAgeDescComboBox.getItemAt(i).toString().equals(label)) {
							jAgeDescComboBox.setSelectedIndex(i);
							break;
						}
					}
					try {
						int m = Integer.parseInt(monthsStr);
						if (m >= 0 && m < jAgeMonthsComboBox.getItemCount()) {
							jAgeMonthsComboBox.setSelectedIndex(m);
						}
						jAgeMonthsComboBox.setEnabled(true);
					} catch (NumberFormatException e) {
						jAgeMonthsComboBox.setSelectedIndex(0);
					}
				}
			} else {
				for (int i = 0; i < jAgeDescComboBox.getItemCount(); i++) {
					if (jAgeDescComboBox.getItemAt(i).toString().equals(agetype)) {
						jAgeDescComboBox.setSelectedIndex(i);
						break;
					}
				}
				jAgeMonthsComboBox.setEnabled(false);
			}
			refreshAgeTypePanel();

		} else {
			if (patient.getBirthDate() != null) {
				jAgeTypeBirthDate.setSelected(true);
				birthDate = patient.getBirthDate();
				calcAge(birthDate);
			} else if (patient.getAge() > 0) {
				jAgeTypeAge.setSelected(true);
				getJAgeFieldYears().setText(String.valueOf(patient.getAge()));
				getJAgeFieldMonths().setText("0");
				getJAgeFieldDays().setText("0");
			}
			refreshAgeTypePanel();
		}
	}

	private void refreshAgeTypePanel() {
		if (jAgeType != null && jAgeTypeSelection != null) {
			jAgeType.remove(jAgeTypeSelection);
			jAgeTypeSelection = getJAgeTypeSelection();
			jAgeType.add(jAgeTypeSelection, BorderLayout.CENTER);
			jAgeType.revalidate();
			jAgeType.repaint();
		}
	}

	private JPanel getJNumberOfChildrenPanel() {
		if (jNumberOfChildrenPanel == null) {
			JLabel jNumberOfChildrenLabel = new JLabel(MessageBundle.getMessage("angal.patient.numberofchildren"));
			jNumberOfChildrenPanel = new JPanel();
			jNumberOfChildrenPanel.setLayout(new BorderLayout());
			JPanel labelPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			labelPanel.add(jNumberOfChildrenLabel);
			jNumberOfChildrenPanel.add(labelPanel, BorderLayout.WEST);
			jNumberOfChildrenPanel.add(getJNumberOfChildrenFieldPanel(), BorderLayout.EAST);
		}
		return jNumberOfChildrenPanel;
	}

	private JPanel getJNumberOfChildrenFieldPanel() {
		if (jNumberOfChildrenTextField == null) {
			jNumberOfChildrenTextField = new JTextField(15);

			jNumberOfChildrenTextField.setDocument(new javax.swing.text.PlainDocument() {
				@Override
				public void insertString(int offs, String str, javax.swing.text.AttributeSet a) throws javax.swing.text.BadLocationException {
					if (str == null) return;
					String filtered = str.replaceAll("[^0-9]", "");
					if (getLength() + filtered.length() <= 2) {
						super.insertString(offs, filtered, a);
					}
				}
			});
			if (!insert && patient.getNumberOfChildren() != null) {
				jNumberOfChildrenTextField.setText(String.valueOf(patient.getNumberOfChildren()));
			} else {
				jNumberOfChildrenTextField.setText("0");
			}
		}
		JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
		panel.add(jNumberOfChildrenTextField);
		return panel;
	}

	private JPanel getJGeographicPositionPanel() {
		if (jGeographicPositionPanel == null) {
			jGeographicPositionPanel = new JPanel();
			jGeographicPositionPanel = setMyBorder(jGeographicPositionPanel,
					MessageBundle.getMessage("angal.patient.geographicposition"));

			String[] positions = {"",
					MessageBundle.getMessage("angal.patient.geographic.in.air"),
					MessageBundle.getMessage("angal.patient.geographic.out.air"),
					MessageBundle.getMessage("angal.patient.geographic.out.district")};
			jGeographicPositionComboBox = new JComboBox<>(positions);
			jGeographicPositionPanel.add(jGeographicPositionComboBox);

			if (!insert && patient.getGeographicPosition() != null) {
				String value = patient.getGeographicPosition();
				if ("dans_l_air".equals(value))
					jGeographicPositionComboBox.setSelectedItem(MessageBundle.getMessage("angal.patient.geographic.in.air"));
				else if ("hors_de_l_air".equals(value))
					jGeographicPositionComboBox.setSelectedItem(MessageBundle.getMessage("angal.patient.geographic.out.air"));
				else if ("hors_du_district".equals(value))
					jGeographicPositionComboBox.setSelectedItem(MessageBundle.getMessage("angal.patient.geographic.out.district"));
			}
		}
		return jGeographicPositionPanel;
	}

	private JPanel getJParentsResidencePanel() {
		if (jParentsResidencePanel == null) {
			JLabel jParentsResidenceLabel = new JLabel(MessageBundle.getMessage("angal.patient.parentsresidence"));
			jParentsResidencePanel = new JPanel();
			jParentsResidencePanel.setLayout(new BorderLayout());
			JPanel labelPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			labelPanel.add(jParentsResidenceLabel);
			jParentsResidencePanel.add(labelPanel, BorderLayout.WEST);
			jParentsResidencePanel.add(getJParentsResidenceFieldPanel(), BorderLayout.EAST);
		}
		return jParentsResidencePanel;
	}

	private JPanel getJBlamaPanel() {
		if (jBlamaPanel == null) {
			JLabel jBlamaLabel = new JLabel(MessageBundle.getMessage("angal.patient.blama"));
			jBlamaPanel = new JPanel();
			jBlamaPanel.setLayout(new BorderLayout());
			JPanel labelPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			labelPanel.add(jBlamaLabel);
			jBlamaPanel.add(labelPanel, BorderLayout.WEST);
			jBlamaPanel.add(getJBlamaFieldPanel(), BorderLayout.EAST);
		}
		return jBlamaPanel;
	}

	private JPanel getJBlamaFieldPanel() {
		if (jBlamaTextField == null) {
			jBlamaTextField = new JTextField(15);
			if (!insert && patient.getBlama() != null) {
				jBlamaTextField.setText(patient.getBlama());
			}
		}
		JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
		panel.add(jBlamaTextField);
		return panel;
	}

	private JPanel getJParentsResidenceFieldPanel() {
		if (jParentsResidenceTextField == null) {
			jParentsResidenceTextField = new JTextField(15);
			if (!insert && patient.getParentsResidence() != null) {
				jParentsResidenceTextField.setText(patient.getParentsResidence());
			}
		}
		JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
		panel.add(jParentsResidenceTextField);
		return panel;
	}

	private JPanel getJTransportMeansPanel() {
		if (jTransportMeansPanel == null) {
			JLabel jTransportMeansLabel = new JLabel(MessageBundle.getMessage("angal.patient.transportmeans"));
			jTransportMeansPanel = new JPanel();
			jTransportMeansPanel.setLayout(new BorderLayout());
			JPanel labelPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
			labelPanel.add(jTransportMeansLabel);
			jTransportMeansPanel.add(labelPanel, BorderLayout.WEST);
			jTransportMeansPanel.add(getJTransportMeansFieldPanel(), BorderLayout.EAST);
		}
		return jTransportMeansPanel;
	}

	private JPanel getJTransportMeansFieldPanel() {
		if (jTransportMeansTextField == null) {
			jTransportMeansTextField = new JTextField(15);
			if (!insert && patient.getTransportMeans() != null) {
				jTransportMeansTextField.setText(patient.getTransportMeans());
			}
		}
		JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, HGAP, VGAP));
		panel.add(jTransportMeansTextField);
		return panel;
	}

	private JPanel getJCountryPanel() {
		if (jCountryPanel == null) {
			jCountryPanel = new JPanel();
			jCountryPanel = setMyBorder(jCountryPanel, MessageBundle.getMessage("angal.patient.country"));

			JPanel comboPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));

			getJCountryComboBox().setPreferredSize(new Dimension(250, 24));
			getJCountryComboBox().setMaximumSize(new Dimension(250, 24));

			comboPanel.add(getJCountryComboBox());
			comboPanel.add(getJCountryAddButton());

			jCountryPanel.add(comboPanel);
		}
		return jCountryPanel;
	}

	private JButton getJCountryAddButton() {
		if (jCountryAddButton == null) {
			ImageIcon addIcon = new ImageIcon("rsc/icons/plus_dialog.png");
			jCountryAddButton = new JButton(addIcon);
			jCountryAddButton.setToolTipText(MessageBundle.getMessage("angal.patient.country.add.tooltip"));

			jCountryAddButton.setContentAreaFilled(false);
			jCountryAddButton.setBorderPainted(false);
			jCountryAddButton.setFocusPainted(false);
			jCountryAddButton.setOpaque(false);

			jCountryAddButton.addActionListener(e -> showCountryDialog());
		}
		return jCountryAddButton;
	}

	private void showCountryDialog() {
		JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(PatientInsertExtended.this),
				MessageBundle.getMessage("angal.patient.country.dialog.title"),
				ModalityType.APPLICATION_MODAL);
		dialog.setLayout(new BorderLayout());
		dialog.setSize(400, 250);
		dialog.setLocationRelativeTo(this);

		JPanel panel = new JPanel(new GridBagLayout());
		panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
		GridBagConstraints gbc = new GridBagConstraints();
		gbc.fill = GridBagConstraints.HORIZONTAL;
		gbc.insets = new Insets(8, 5, 8, 5);

		gbc.gridx = 0;
		gbc.gridy = 0;
		gbc.gridwidth = 1;
		gbc.weightx = 0.3;
		JLabel isoLabel = new JLabel(MessageBundle.getMessage("angal.patient.country.iso.label"));
		panel.add(isoLabel, gbc);

		gbc.gridx = 1;
		gbc.gridwidth = 2;
		gbc.weightx = 0.7;
		JTextField isoCodeField = new JTextField(20);
		isoCodeField.setDocument(new javax.swing.text.PlainDocument() {
			@Override
			public void insertString(int offs, String str, javax.swing.text.AttributeSet a) throws javax.swing.text.BadLocationException {
				if (str == null) return;
				if (getLength() + str.length() <= 2) {
					String filtered = str.replaceAll("[^A-Za-z]", "");
					super.insertString(offs, filtered.toUpperCase(), a);
				}
			}
		});
		panel.add(isoCodeField, gbc);

		gbc.gridx = 0;
		gbc.gridy = 1;
		gbc.gridwidth = 1;
		gbc.weightx = 0.3;
		JLabel phoneLabel = new JLabel(MessageBundle.getMessage("angal.patient.country.phone.label"));
		panel.add(phoneLabel, gbc);

		gbc.gridx = 1;
		gbc.gridwidth = 2;
		gbc.weightx = 0.7;
		JTextField phoneCodeField = new JTextField(20);
		phoneCodeField.setDocument(new javax.swing.text.PlainDocument() {
			@Override
			public void insertString(int offs, String str, javax.swing.text.AttributeSet a) throws javax.swing.text.BadLocationException {
				if (str == null) return;
				String filtered = str.replaceAll("[^0-9+\\-\\s()]", "");
				super.insertString(offs, filtered, a);
			}
		});
		panel.add(phoneCodeField, gbc);

		gbc.gridx = 0;
		gbc.gridy = 2;
		gbc.gridwidth = 1;
		gbc.weightx = 0.3;
		JLabel nameLabel = new JLabel(MessageBundle.getMessage("angal.patient.country.name.label"));
		panel.add(nameLabel, gbc);

		gbc.gridx = 1;
		gbc.gridwidth = 2;
		gbc.weightx = 0.7;
		JTextField nameField = new JTextField(20);
		panel.add(nameField, gbc);

		gbc.gridx = 0;
		gbc.gridy = 3;
		gbc.gridwidth = 3;
		gbc.weightx = 1;
		JLabel requiredLabel = new JLabel(MessageBundle.getMessage("angal.patient.country.required.fields.txt"));
		requiredLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
		panel.add(requiredLabel, gbc);

		JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
		JButton okButton = new JButton(MessageBundle.getMessage("angal.common.ok.btn"));
		JButton cancelButton = new JButton(MessageBundle.getMessage("angal.common.cancel.btn"));

		okButton.setMnemonic(MessageBundle.getMnemonic("angal.common.ok.btn.key"));
		cancelButton.setMnemonic(MessageBundle.getMnemonic("angal.common.cancel.btn.key"));

		okButton.addActionListener(ev -> {
			String isoCode = isoCodeField.getText().trim().toUpperCase();
			String phoneCodeStr = phoneCodeField.getText().trim();
			String name = nameField.getText().trim();

			if (isoCode.isEmpty()) {
				MessageDialog.error(dialog, MessageBundle.getMessage("angal.patient.country.iso.required.msg"));
				return;
			}
			if (isoCode.length() != 2) {
				MessageDialog.error(dialog, MessageBundle.getMessage("angal.patient.country.iso.length.msg"));
				return;
			}
			if (phoneCodeStr.isEmpty()) {
				MessageDialog.error(dialog, MessageBundle.getMessage("angal.patient.country.phone.required.msg"));
				return;
			}
			if (name.isEmpty()) {
				MessageDialog.error(dialog, MessageBundle.getMessage("angal.patient.country.name.required.msg"));
				return;
			}

			try {
				CountryIoOperations countryIoOperations = Context.getApplicationContext().getBean(CountryIoOperations.class);

				if (countryIoOperations.getCountryByIsoCode(isoCode).isPresent()) {
					MessageDialog.error(dialog, MessageBundle.getMessage("angal.patient.country.iso.exists.msg"));
					return;
				}
				if (countryIoOperations.getCountryByPhoneCode(phoneCodeStr).isPresent()) {
					MessageDialog.error(dialog, MessageBundle.formatMessage("angal.country.phonecode.exists.msg", phoneCodeStr));
					return;
				}
				if (countryIoOperations.getCountryByName(name).isPresent()) {
					MessageDialog.error(dialog, MessageBundle.formatMessage("angal.country.name.exists.msg", name));
					return;
				}

				if (countryIoOperations.getCountryByPhoneCode(phoneCodeStr).isPresent()) {
					MessageDialog.error(dialog, MessageBundle.formatMessage("angal.country.phonecode.exists.msg", phoneCodeStr));
					return;
				}
				if (countryIoOperations.getCountryByName(name).isPresent()) {
					MessageDialog.error(dialog, MessageBundle.formatMessage("angal.country.name.exists.msg", name));
					return;
				}

				Country newCountry = new Country(isoCode, phoneCodeStr, name);
				Country savedCountry = countryIoOperations.saveCountry(newCountry);

				jCountryComboBox.addItem(savedCountry);
				jCountryComboBox.setSelectedItem(savedCountry);

				dialog.dispose();

			} catch (OHServiceException ex) {
				OHServiceExceptionUtil.showMessages(ex, dialog);
			} catch (Exception ex) {
				LOGGER.error(ex.getMessage(), ex);
				MessageDialog.error(dialog, MessageBundle.getMessage("angal.patient.country.save.error.msg"));
			}
		});

		cancelButton.addActionListener(ev -> dialog.dispose());

		buttonPanel.add(okButton);
		buttonPanel.add(cancelButton);

		dialog.add(panel, BorderLayout.CENTER);
		dialog.add(buttonPanel, BorderLayout.SOUTH);
		dialog.setVisible(true);
	}

	private JComboBox<Country> getJCountryComboBox() {
		if (jCountryComboBox == null) {
			jCountryComboBox = new JComboBox<>();
			jCountryComboBox.addItem(null);

			CountryIoOperations countryIoOperations = Context.getApplicationContext().getBean(CountryIoOperations.class);
			try {
				List<Country> countries = countryIoOperations.getAllCountries();
				for (Country c : countries) {
					jCountryComboBox.addItem(c);
				}
			} catch (Exception e) {
				MessageDialog.error(this, MessageBundle.getMessage("angal.country.load.error.msg"));
			}

			if (!insert && patient.getCountry() != null) {
				try {
					int countryId = patient.getCountry().getId();
					for (int i = 0; i < jCountryComboBox.getItemCount(); i++) {
						Country c = jCountryComboBox.getItemAt(i);
						if (c != null && c.getId() == countryId) {
							jCountryComboBox.setSelectedItem(c);
							break;
						}
					}
				} catch (LazyInitializationException ex) {
					MessageDialog.warning(this, MessageBundle.getMessage("angal.patient.country.load.error.msg"));
				}
			}

			jCountryComboBox.addActionListener(e -> {
				if (!insert && e.getActionCommand().equals("comboBoxChanged") && jCountryComboBox.hasFocus()) {
					Country selectedCountry = (Country) jCountryComboBox.getSelectedItem();
					if (selectedCountry != null && selectedCountry.getPhoneCode() != null) {
						String rawCode = selectedCountry.getPhoneCode().trim();
						String phoneCode = rawCode.startsWith("+") ? rawCode : "+" + rawCode;
						jPhoneCodeTextField.setText(phoneCode);
						jPhoneCodeTextField.setBackground(new Color(220, 240, 255));
					} else {
						jPhoneCodeTextField.setText("+");
						jPhoneCodeTextField.setBackground(UIManager.getColor("TextField.inactiveBackground"));
					}
				} else if (insert) {
					Country selectedCountry = (Country) jCountryComboBox.getSelectedItem();
					if (selectedCountry != null && selectedCountry.getPhoneCode() != null) {
						String rawCode = selectedCountry.getPhoneCode().trim();
						String phoneCode = rawCode.startsWith("+") ? rawCode : "+" + rawCode;
						jPhoneCodeTextField.setText(phoneCode);
						jPhoneCodeTextField.setBackground(new Color(220, 240, 255));
					} else {
						jPhoneCodeTextField.setText("+");
						jPhoneCodeTextField.setBackground(UIManager.getColor("TextField.inactiveBackground"));
					}
				}
			});
		}
		return jCountryComboBox;
	}

	private JPanel getJAffiliatedPatientPanel() {
		if (jAffiliatedPatientPanel == null) {
			jAffiliatedPatientPanel = new JPanel();
			jAffiliatedPatientPanel = setMyBorder(jAffiliatedPatientPanel,
					MessageBundle.getMessage("angal.patient.affiliation.border"));
			jAffiliatedPatientPanel.setLayout(new BoxLayout(jAffiliatedPatientPanel, BoxLayout.Y_AXIS));

			JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
			jAffiliatedCheckBox = new JCheckBox(MessageBundle.getMessage("angal.patient.affiliation.employee"));
			topPanel.add(jAffiliatedCheckBox);
			jAffiliatedPatientPanel.add(topPanel);

			JPanel rightPanel = new JPanel(new BorderLayout(5, 0));
			rightPanel.add(getJAffiliatedPatientTextField(), BorderLayout.CENTER);

			JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
			buttonPanel.add(getJAffiliatedPatientSearchButton());
			buttonPanel.add(getJAffiliatedPatientClearButton());
			rightPanel.add(buttonPanel, BorderLayout.EAST);

			jAffiliatedPatientPanel.add(rightPanel);

			jAffiliatedCheckBox.addActionListener(e -> {
				boolean isEmployee = jAffiliatedCheckBox.isSelected();
				boolean enabled = !isEmployee;
				jAffiliatedPatientTextField.setEnabled(enabled);
				jAffiliatedPatientSearchButton.setEnabled(enabled);
				jAffiliatedPatientClearButton.setEnabled(enabled);
				if (isEmployee) {
					jAffiliatedPatientTextField.setText("");
					patient.setAffiliatedPatient(null);
				}
			});

			jAffiliatedPatientTextField.setEnabled(true);
			jAffiliatedPatientSearchButton.setEnabled(true);
			jAffiliatedPatientClearButton.setEnabled(true);
		}
		return jAffiliatedPatientPanel;
	}

	private JTextField getJAffiliatedPatientTextField() {
		if (jAffiliatedPatientTextField == null) {
			jAffiliatedPatientTextField = new JTextField(15);
			jAffiliatedPatientTextField.setEditable(true);
			jAffiliatedPatientTextField.setToolTipText(MessageBundle.getMessage("angal.patient.affiliation.type.search"));

			jAffiliatedPatientTextField.addKeyListener(new java.awt.event.KeyAdapter() {
				@Override
				public void keyPressed(java.awt.event.KeyEvent e) {
					if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER) {
						String searchText = jAffiliatedPatientTextField.getText().trim();
						if (!searchText.isEmpty()) {
							SelectPatient selectPatient = new SelectPatient(
									PatientInsertExtended.this,
									searchText
							);
							selectPatient.addSelectionListener(selectedPatient -> {
								setAffiliatedPatient(selectedPatient);
							});
							selectPatient.setVisible(true);
						} else {
							SelectPatient selectPatient = new SelectPatient(PatientInsertExtended.this, false, false);
							selectPatient.addSelectionListener(selectedPatient -> {
								setAffiliatedPatient(selectedPatient);
							});
							selectPatient.setVisible(true);
						}
					}
				}
			});

			if (!insert && patient.getAffiliatedPatient() != null) {
				try {
					String affiliatedName = patient.getAffiliatedPatient().getName();
					jAffiliatedPatientTextField.setText(affiliatedName);
					jAffiliatedPatientTextField.setEditable(false);
					jAffiliatedPatientTextField.setBackground(UIManager.getColor("TextField.inactiveBackground"));
				} catch (LazyInitializationException ex) {
					try {
						Integer affiliatedCode = patient.getAffiliatedPatient().getCode();
						Patient reloaded = patientBrowserManager.getPatientById(affiliatedCode);
						if (reloaded != null) {
							patient.setAffiliatedPatient(reloaded);
							jAffiliatedPatientTextField.setText(reloaded.getName());
							jAffiliatedPatientTextField.setEditable(false);
							jAffiliatedPatientTextField.setBackground(UIManager.getColor("TextField.inactiveBackground"));
						}
					} catch (OHServiceException ohEx) {
						OHServiceExceptionUtil.showMessages(ohEx);
						LOGGER.error("Unable to reload affiliated patient: {}", ohEx.getMessage(), ohEx);
					}
				}
			}
		}
		return jAffiliatedPatientTextField;
	}

	private void setAffiliatedPatient(Patient selectedPatient) {
		if (selectedPatient == null) {
			return;
		}
		if (patient.getCode() != null && patient.getCode().equals(selectedPatient.getCode())) {
			MessageDialog.error(this, MessageBundle.getMessage("angal.patient.affiliation.cannotselectsamepatient.msg"));
			Patient currentAffiliated = patient.getAffiliatedPatient();
			jAffiliatedPatientTextField.setText(currentAffiliated != null ? currentAffiliated.getName() : "");
			return;
		}
		patient.setAffiliatedPatient(selectedPatient);
		jAffiliatedPatientTextField.setText(selectedPatient.getName());
		jAffiliatedPatientTextField.setEditable(false);
		jAffiliatedPatientTextField.setBackground(UIManager.getColor("TextField.inactiveBackground"));
	}

	private JButton getJAffiliatedPatientSearchButton() {
		if (jAffiliatedPatientSearchButton == null) {
			String searchText = jAffiliatedPatientTextField.getText().trim();
			ImageIcon searchIcon = new ImageIcon("rsc/icons/pick_patient_button.png");
			jAffiliatedPatientSearchButton = new JButton(MessageBundle.getMessage("angal.patient.affiliation.select"), searchIcon);
			jAffiliatedPatientSearchButton.setToolTipText(MessageBundle.getMessage("angal.patient.affiliation.select.patient"));
			jAffiliatedPatientSearchButton.addActionListener(e -> {
				SelectPatient selectPatient = new SelectPatient(
						this,
                        jAffiliatedPatientTextField.getText().trim()
				);
				selectPatient.addSelectionListener(selectedPatient -> {
					setAffiliatedPatient(selectedPatient);
				});
				selectPatient.setVisible(true);
			});
		}
		return jAffiliatedPatientSearchButton;
	}

	private JButton getJAffiliatedPatientClearButton() {
		if (jAffiliatedPatientClearButton == null) {
			ImageIcon clearIcon = new ImageIcon("rsc/icons/remove_patient_button.png");
			jAffiliatedPatientClearButton = new JButton(clearIcon);
			jAffiliatedPatientClearButton.setToolTipText(MessageBundle.getMessage("angal.patient.affiliation.clear.tooltip"));
			jAffiliatedPatientClearButton.setPreferredSize(new Dimension(25, 25));
			jAffiliatedPatientClearButton.addActionListener(e -> {
				jAffiliatedPatientTextField.setText("");
				jAffiliatedPatientTextField.setEditable(true);
				jAffiliatedPatientTextField.setBackground(UIManager.getColor("TextField.background"));
				patient.setAffiliatedPatient(null);
			});
		}
		return jAffiliatedPatientClearButton;
	}
}
