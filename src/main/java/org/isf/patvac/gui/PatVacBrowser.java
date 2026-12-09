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
package org.isf.patvac.gui;

import static org.isf.utils.Constants.DATE_FORMATTER;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import javax.swing.*;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SpringLayout;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumnModel;

import org.isf.generaldata.GeneralData;
import org.isf.generaldata.MessageBundle;
import org.isf.menu.gui.MainMenu;
import org.isf.menu.manager.Context;
import org.isf.patient.model.Patient;
import org.isf.patvac.manager.PatVacManager;
import org.isf.patvac.model.PatientVaccine;
import org.isf.stat.gui.report.GenericReportPatientVaccine;
import org.isf.utils.exception.OHServiceException;
import org.isf.utils.exception.gui.OHServiceExceptionUtil;
import org.isf.utils.jobjects.GoodDateChooser;
import org.isf.utils.jobjects.MessageDialog;
import org.isf.utils.jobjects.ModalJFrame;
import org.isf.utils.jobjects.VoLimitedTextField;
import org.isf.utils.layout.SpringUtilities;
import org.isf.utils.time.TimeTools;
import org.isf.vaccine.manager.VaccineBrowserManager;
import org.isf.vaccine.model.Vaccine;
import org.isf.vactype.manager.VaccineTypeBrowserManager;
import org.isf.vactype.model.VaccineType;

import com.github.lgooddatepicker.zinternaltools.WrapLayout;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/**
 * PatVacBrowser - list all patient's vaccines
 */
public class PatVacBrowser extends ModalJFrame {

	private static final long serialVersionUID = 1L;

	private VaccineTypeBrowserManager vaccineTypeBrowserManager = Context.getApplicationContext().getBean(VaccineTypeBrowserManager.class);
	private	VaccineBrowserManager vaccineBrowserManager = Context.getApplicationContext().getBean(VaccineBrowserManager.class);
	private PatVacManager patVacManager = Context.getApplicationContext().getBean(PatVacManager.class);

	private JPanel jContentPane;
	private JPanel jButtonPanel;
	private JButton buttonEdit;
	private JButton buttonNew;
	private JButton buttonDelete;
	private JButton buttonReport;
	private JButton buttonClose;
	private JButton filterButton;
	private JPanel jSelectionPanel;
	private JPanel jAgePanel;
	private VoLimitedTextField jAgeFromTextField;
	private VoLimitedTextField jAgeToTextField;
	private Integer ageTo = null;
	private Integer ageFrom = null;
	private JPanel sexPanel;
	private JRadioButton radiom;
	private JRadioButton radiof;
	private JRadioButton radioa;
	private JLabel rowCounter;
	private String rowCounterText = initRowCounterText();

	private static String initRowCounterText() {
		String count = MessageBundle.getMessage("angal.patvac.count").trim();
		if (count.endsWith(":")) {
			count = count.substring(0, count.length() - 1).trim();
		}
		return count + ": ";
	}
	
	private JTable jTable;
	private JComboBox vaccineComboBox;
	private JComboBox vaccineTypeComboBox;
	private int pfrmHeight;
	private List<PatientVaccine> lPatVac;
	private JTextField patientSearchField;
	private JTextField villageFilterField;

	private int currentPage = 0;
	private static final int PAGE_SIZE = 100;
	private long totalElements = 0;
	private int totalPages = 0;
	private JButton jPrevButton;
	private JButton jNextButton;
	private JComboBox<Integer> jPageComboBox;
	private JLabel jPageLabel;
	private JLabel jElementsLabel;

	private String[] pColumns = {
			MessageBundle.getMessage("angal.common.patientid.txt").toUpperCase(),
			MessageBundle.getMessage("angal.common.patient.txt").toUpperCase(),
			MessageBundle.getMessage("angal.common.sex.txt").toUpperCase(),
			MessageBundle.getMessage("angal.common.age.txt").toUpperCase(),
			MessageBundle.getMessage("angal.common.date.txt").toUpperCase(),
			MessageBundle.getMessage("angal.patvac.vaccine.col").toUpperCase(),
			MessageBundle.getMessage("angal.patvac.vaccinetype.col").toUpperCase(),
			MessageBundle.getMessage("angal.patvac.village").toUpperCase()
	};
	private int[] pColumnWidth = {80, 150, 50, 50,100, 150, 150,100};
	private boolean[] columnsVisible = {true, GeneralData.PATIENTVACCINEEXTENDED, true, true, true, true,true,true};
	private PatVacBrowsingModel model;
	private PatientVaccine patientVaccine;
	private int selectedrow;
	private GoodDateChooser dateFrom;
	private GoodDateChooser dateTo;
	private JPanel dateFilterPanel;
	private final JFrame myFrame;

	public PatVacBrowser() {
		super();
		myFrame = this;
		initialize();
		loadPage(0);
		setVisible(true);
	}

	/**
	 * This method initializes this Frame, sets the correct Dimensions
	 */
	private void initialize() {
		setTitle(MessageBundle.getMessage("angal.patvac.patientvaccinebrowser.title"));
		this.setContentPane(getJContentPane());
		setPreferredSize(new Dimension(1680, 670));
		setMinimumSize(new Dimension(880, 510));
		pack();
		updateRowCounter();
		this.setLocationRelativeTo(null);
	}

	/**
	 * Updates the pagination controls (buttons, combo box, labels) based on current page state.
	 */
	private void updatePaginationControls() {
		jPrevButton.setEnabled(currentPage > 0);
		jNextButton.setEnabled(currentPage + 1 < totalPages);

		java.awt.event.ActionListener[] listeners = jPageComboBox.getActionListeners();
		for (java.awt.event.ActionListener l : listeners) {
			jPageComboBox.removeActionListener(l);
		}
		jPageComboBox.removeAllItems();
		for (int i = 1; i <= totalPages; i++) {
			jPageComboBox.addItem(i);
		}
		if (totalPages > 0) {
			jPageComboBox.setSelectedItem(currentPage + 1);
		}
		jPageComboBox.setEnabled(totalPages > 1);

		for (java.awt.event.ActionListener l : listeners) {
			jPageComboBox.addActionListener(l);
		}

		jPageLabel.setText(MessageBundle.formatMessage("angal.common.page.label") + ": "
				+ (totalPages == 0 ? 0 : currentPage + 1) + "/" + totalPages);
		jElementsLabel.setText(MessageBundle.formatMessage("angal.patvac.total.label", totalElements));
	}

	/**
	 * Loads a specific page of patient vaccines based on current filters.
	 */
	private void loadPage(int page) {
		try {
			String vaccineTypeCode = null;
			String vaccineCode = null;

			if (vaccineTypeComboBox != null && vaccineTypeComboBox.getSelectedItem() != null) {
				VaccineType vt = (VaccineType) vaccineTypeComboBox.getSelectedItem();
				if (vt.getCode() != null && !vt.getCode().isEmpty()
						&& !vt.getDescription().equals(MessageBundle.getMessage("angal.patvac.allvaccinetype"))) {
					vaccineTypeCode = vt.getCode();
				}
			}

			if (vaccineComboBox != null && vaccineComboBox.getSelectedItem() != null) {
				Vaccine v = (Vaccine) vaccineComboBox.getSelectedItem();
				if (v.getCode() != null && !v.getCode().isEmpty()
						&& !v.getDescription().equals(MessageBundle.getMessage("angal.patvac.allvaccine"))) {
					vaccineCode = v.getCode();
				}
			}
			String patientSearchText = patientSearchField != null ? patientSearchField.getText().trim() : "";
			String villageText = villageFilterField != null ? villageFilterField.getText().trim() : "";

			char sex;
			if (radiof != null && radiof.isSelected()) {
				sex = 'F';
			} else if (radiom != null && radiom.isSelected()) {
				sex = 'M';
			} else {
				sex = 'A';
			}

			LocalDateTime dateFrom = this.dateFrom != null ? this.dateFrom.getDateStartOfDay() : null;
			LocalDateTime dateTo = this.dateTo != null ? this.dateTo.getDateEndOfDay() : null;

			Integer ageFromValue = ageFrom;
			Integer ageToValue = ageTo;

			Pageable pageable = PageRequest.of(page, PAGE_SIZE);

			Page<PatientVaccine> pageResult = patVacManager.getPatientVaccinePage(
					vaccineTypeCode, vaccineCode, dateFrom, dateTo, sex,
					ageFromValue, ageToValue, patientSearchText, villageText, pageable);
			lPatVac = pageResult.getContent();
			currentPage = pageResult.getNumber();
			totalPages = pageResult.getTotalPages();
			totalElements = pageResult.getTotalElements();

			updatePaginationControls();
			model.fireTableDataChanged();
			jTable.updateUI();
			updateRowCounter();

		} catch (OHServiceException e) {
			OHServiceExceptionUtil.showMessages(e);
			lPatVac = new ArrayList<>();
			currentPage = 0;
			totalPages = 0;
			totalElements = 0;
			updatePaginationControls();
			model.fireTableDataChanged();
			jTable.updateUI();
			updateRowCounter();
		}
	}

	/**
	 * This method initializes the pagination panel with navigation controls.
	 */
	private JPanel getPaginationPanel() {
		JPanel panel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 5));

		jPrevButton = new JButton("<");
		jPrevButton.setEnabled(false);
		jPrevButton.addActionListener(e -> {
			if (currentPage > 0) {
				loadPage(currentPage - 1);
			}
		});

		jPageComboBox = new JComboBox<>();
		jPageComboBox.setPreferredSize(new Dimension(80, 25));
		jPageComboBox.addActionListener(e -> {
			if (jPageComboBox.getSelectedItem() != null) {
				int selected = (int) jPageComboBox.getSelectedItem() - 1;
				if (selected != currentPage) {
					loadPage(selected);
				}
			}
		});

		jPageLabel = new JLabel();
		jNextButton = new JButton(">");
		jNextButton.setEnabled(false);
		jNextButton.addActionListener(e -> {
			if (currentPage + 1 < totalPages) {
				loadPage(currentPage + 1);
			}
		});

		jElementsLabel = new JLabel();

		panel.add(jPrevButton);
		panel.add(jPageComboBox);
		panel.add(jPageLabel);
		panel.add(jNextButton);
		panel.add(jElementsLabel);

		return panel;
	}

	/**
	 * This method initializes jContentPane, adds the main parts of the frame
	 *
	 * @return jContentPanel (JPanel)
	 */
	private JPanel getJContentPane() {
		if (jContentPane == null) {
			jContentPane = new JPanel();
			jContentPane.setLayout(new BorderLayout());
			JPanel southPanel = new JPanel(new BorderLayout());
			southPanel.add(getPaginationPanel(), BorderLayout.NORTH);
			southPanel.add(getJButtonPanel(), BorderLayout.SOUTH);
			jContentPane.add(southPanel, BorderLayout.SOUTH);
			jContentPane.add(getJSelectionPanel(), BorderLayout.WEST);
			jContentPane.add(new JScrollPane(getJTable()), BorderLayout.CENTER);
			validate();
		}
		return jContentPane;
	}
	
	
	/**
	 * This method initializes JButtonPanel, that contains the buttons of the
	 * frame (on the bottom)
	 * 
	 * @return JButtonPanel (JPanel)
	 */
	private JPanel getJButtonPanel() {
		if (jButtonPanel == null) {
			jButtonPanel = new JPanel(new WrapLayout());
			if (MainMenu.checkUserGrants("btnpatientvaccinenew")) {
				jButtonPanel.add(getButtonNew(), null);
			}
			if (MainMenu.checkUserGrants("btnpatientvaccineedit")) {
				jButtonPanel.add(getButtonEdit(), null);
			}
			if (MainMenu.checkUserGrants("btnpatientvaccinedel")) {
				jButtonPanel.add(getButtonDelete(), null);
			}
			jButtonPanel.add(getButtonReport(), null);
			jButtonPanel.add(getCloseButton(), null);
		}
		return jButtonPanel;
	}

	/**
	 * This method initializes buttonNew, that loads patientVaccineEdit Mask
	 *
	 * @return buttonNew (JButton)
	 */
	private JButton getButtonNew() {
		if (buttonNew == null) {
			buttonNew = new JButton(MessageBundle.getMessage("angal.common.new.btn"));
			buttonNew.setMnemonic(MessageBundle.getMnemonic("angal.common.new.btn.key"));
			buttonNew.addActionListener(actionEvent -> {
				LocalDateTime now = TimeTools.getNow();
				patientVaccine = new PatientVaccine(0, 0, now, new Patient(),
						new Vaccine("", "", new VaccineType("", "")), 0);

				PatVacEdit editRecord = new PatVacEdit(myFrame, patientVaccine, true);
				SwingUtilities.invokeLater(() -> {
					currentPage = 0;
					loadPage(0);
				});
			});
		}
		return buttonNew;
	}

	/**
	 * This method initializes buttonEdit, that loads patientVaccineEdit Mask
	 *
	 * @return buttonEdit (JButton)
	 */
	private JButton getButtonEdit() {
		if (buttonEdit == null) {
			buttonEdit = new JButton(MessageBundle.getMessage("angal.common.edit.btn"));
			buttonEdit.setMnemonic(MessageBundle.getMnemonic("angal.common.edit.btn.key"));
			buttonEdit.addActionListener(actionEvent -> {
				if (jTable.getSelectedRow() < 0) {
					MessageDialog.error(null, "angal.common.pleaseselectarow.msg");
					return;
				}

				selectedrow = jTable.getSelectedRow();
				patientVaccine = (PatientVaccine) model.getValueAt(selectedrow, -1);

				PatVacEdit editRecord = new PatVacEdit(myFrame, patientVaccine, false);
				SwingUtilities.invokeLater(() -> {
					loadPage(currentPage);
				});
			});
		}
		return buttonEdit;
	}

	/**
	 * This method initializes buttonDelete, that loads patientVaccineEdit Mask
	 * 
	 * @return buttonDelete (JButton)
	 */
	private JButton getButtonDelete() {
		if (buttonDelete == null) {
			buttonDelete = new JButton(MessageBundle.getMessage("angal.common.delete.btn"));
			buttonDelete.setMnemonic(MessageBundle.getMnemonic("angal.common.delete.btn.key"));
			buttonDelete.addActionListener(actionEvent -> {
				if (jTable.getSelectedRow() < 0) {
					MessageDialog.error(null, "angal.common.pleaseselectarow.msg");
					return;
				}
				selectedrow = jTable.getSelectedRow();
				patientVaccine = (PatientVaccine) model.getValueAt(selectedrow, -1);
				int answer = MessageDialog.yesNo(null, "angal.patvac.deletepatientvaccine.fmt.msg",
						patientVaccine.getVaccineDate().format(DATE_FORMATTER),
						patientVaccine.getVaccine().getDescription(),
						patientVaccine.getPatName());

				if (answer == JOptionPane.YES_OPTION) {
					try {
						patVacManager.deletePatientVaccine(patientVaccine);
						loadPage(currentPage);
					} catch (OHServiceException e) {
						OHServiceExceptionUtil.showMessages(e);
					}
				}
			});
		}
		return buttonDelete;
	}

	/**
	 * This method initializes buttonReport
	 *
	 * @return buttonReport (JButton)
	 */
	private JButton getButtonReport() {
		if (buttonReport == null) {
			buttonReport = new JButton(MessageBundle.getMessage("angal.common.report.btn"));
			buttonReport.setMnemonic(MessageBundle.getMnemonic("angal.common.report.btn.key"));
			buttonReport.addActionListener(e -> launchReport());
		}
		return buttonReport;
	}

	/**
	 * Launches the statistical vaccination report in PDF.
	 */
	private void launchReport() {
		if (!validateAndSyncAgeFields()) {
			return;
		}
		String vaccineTypeCode = null;
		String vaccineCode = null;

		if (vaccineTypeComboBox != null && vaccineTypeComboBox.getSelectedItem() != null) {
			VaccineType vt = (VaccineType) vaccineTypeComboBox.getSelectedItem();
			if (vt.getCode() != null && !vt.getCode().isEmpty()
					&& !vt.getDescription().equals(MessageBundle.getMessage("angal.patvac.allvaccinetype"))) {
				vaccineTypeCode = vt.getCode();
			}
		}

		if (vaccineComboBox != null && vaccineComboBox.getSelectedItem() != null) {
			Vaccine v = (Vaccine) vaccineComboBox.getSelectedItem();
			if (v.getCode() != null && !v.getCode().isEmpty()
					&& !v.getDescription().equals(MessageBundle.getMessage("angal.patvac.allvaccine"))) {
				vaccineCode = v.getCode();
			}
		}
		String patientSearchText = patientSearchField != null ? patientSearchField.getText().trim() : "";
		String villageText = villageFilterField != null ? villageFilterField.getText().trim() : "";

		char sex;
		if (radiof != null && radiof.isSelected()) {
			sex = 'F';
		} else if (radiom != null && radiom.isSelected()) {
			sex = 'M';
		} else {
			sex = 'A';
		}

		LocalDateTime dateFrom = this.dateFrom != null ? this.dateFrom.getDateStartOfDay() : null;
		LocalDateTime dateTo = this.dateTo != null ? this.dateTo.getDateEndOfDay() : null;

		Integer ageFromValue = ageFrom;
		Integer ageToValue = ageTo;

		new GenericReportPatientVaccine(vaccineTypeCode, vaccineCode, dateFrom, dateTo, sex,
				ageFromValue, ageToValue, patientSearchText, villageText);
	}
	
	/**
	 * This method initializes buttonClose
	 * 
	 * @return buttonClose (JButton)
	 */
	private JButton getCloseButton() {
		if (buttonClose == null) {
			buttonClose = new JButton(MessageBundle.getMessage("angal.common.close.btn"));
			buttonClose.setMnemonic(MessageBundle.getMnemonic("angal.common.close.btn.key"));
			buttonClose.addActionListener(actionEvent -> dispose());
		}
		return buttonClose;
	}

	/**
	 * This method initializes JSelectionPanel, that contains the filter objects
	 * 
	 * @return JSelectionPanel (JPanel)
	 */
	private JPanel getJSelectionPanel() {
		if (jSelectionPanel == null) {
			jSelectionPanel = new JPanel();
			jSelectionPanel.setPreferredSize(new Dimension(280, pfrmHeight));

			jSelectionPanel.add(getPatientFilterPanel());
			jSelectionPanel.add(getVillageFilterPanel());

			jSelectionPanel.add(getVaccineTypePanel());
			jSelectionPanel.add(getVaccinePanel());
			
			jSelectionPanel.add(getDateFilterPanel());
			jSelectionPanel.add(getAgePanel());

			jSelectionPanel.add(getSexPanel());
			jSelectionPanel.add(getFilterPanel());
			jSelectionPanel.add(getRowCounterPanel());
		}
		return jSelectionPanel;
	}

	/**
	 * This method initializes getVaccineTypePanel
	 * 
	 * @return vaccineTypePanel  (JPanel)
	 */
	private JPanel getVaccineTypePanel() {

		JPanel vaccineTypePanel = new JPanel();

		vaccineTypePanel.setLayout(new BoxLayout(vaccineTypePanel, BoxLayout.Y_AXIS));
		JPanel label1Panel = new JPanel(new FlowLayout(FlowLayout.CENTER));
		label1Panel.add(new JLabel(MessageBundle.getMessage("angal.patvac.selectavaccinetype")));
		vaccineTypePanel.add(label1Panel);

		label1Panel = new JPanel(new FlowLayout(FlowLayout.CENTER));
		label1Panel.add(getComboVaccineTypes());
		vaccineTypePanel.add(label1Panel, null);
		return vaccineTypePanel;
	}

	/**
	 * This method initializes getVaccinePanel
	 * 
	 * @return vaccinePanel  (JPanel)
	 */
	private JPanel getVaccinePanel() {

		JPanel vaccinePanel = new JPanel();

		vaccinePanel.setLayout(new BoxLayout(vaccinePanel, BoxLayout.Y_AXIS));
		JPanel label1Panel = new JPanel(new FlowLayout(FlowLayout.CENTER));
		label1Panel.add(new JLabel(MessageBundle.getMessage("angal.patvac.selectavaccine")));
		vaccinePanel.add(label1Panel);

		label1Panel = new JPanel(new FlowLayout(FlowLayout.CENTER));
		label1Panel.add(getComboVaccines());
		vaccinePanel.add(label1Panel, null);
		return vaccinePanel;
	}

	/**
	 * This method initializes getAgePanel
	 * 
	 * @return jAgePanel  (JPanel)
	 */
	private JPanel getAgePanel() {
		if (jAgePanel == null) {
			jAgePanel = new JPanel();
			jAgePanel.setLayout(new BoxLayout(getAgePanel(), BoxLayout.Y_AXIS));

			JPanel label1Panel = new JPanel(new FlowLayout(FlowLayout.CENTER));
			label1Panel.add(new JLabel(MessageBundle.getMessage("angal.common.agefrom.label")), null);
			jAgePanel.add(label1Panel);
			label1Panel.add(getJAgeFromTextField(), null);
			jAgePanel.add(label1Panel);

			label1Panel = new JPanel(new FlowLayout(FlowLayout.CENTER));
			label1Panel.add(new JLabel(MessageBundle.getMessage("angal.common.ageto.label")), null);
			jAgePanel.add(label1Panel);
			label1Panel.add(getJAgeToTextField(), null);
			jAgePanel.add(label1Panel);
		}
		return jAgePanel;
	}
	
	/**
	 * This method initializes getSexPanel
	 * 
	 * @return sexPanel  (JPanel)
	 */
	public JPanel getSexPanel() {
		if (sexPanel == null) {
			sexPanel = new JPanel();
			sexPanel.setLayout(new BoxLayout(sexPanel, BoxLayout.Y_AXIS));
			JPanel label1Panel = new JPanel(new FlowLayout(FlowLayout.CENTER));
			label1Panel.add(new JLabel(MessageBundle.getMessage("angal.common.selectsex.txt")), null);
			sexPanel.add(label1Panel);
			
			label1Panel = new JPanel(new FlowLayout(FlowLayout.CENTER));
			ButtonGroup group = new ButtonGroup();
			radiom = new JRadioButton(MessageBundle.getMessage("angal.common.male.btn"));
			radiof = new JRadioButton(MessageBundle.getMessage("angal.common.female.btn"));
			radioa = new JRadioButton(MessageBundle.getMessage("angal.common.all.btn"));
			radioa.setSelected(true);
			group.add(radiom);
			group.add(radiof);
			group.add(radioa);
			
			label1Panel.add(radioa);
			sexPanel.add(label1Panel);
			label1Panel.add(radiom);
			sexPanel.add(label1Panel);
			label1Panel.add(radiof);
			sexPanel.add(label1Panel);
		}
		return sexPanel;
	}
	
	/**
	 * This method initializes getFilterPanel 
	 * 
	 * @return filterPanel  (JPanel)
	 */
	private JPanel getFilterPanel() {

		JPanel filterPanel = new JPanel();
		filterPanel.setPreferredSize(new Dimension(280, 40));
		filterPanel.setLayout(new FlowLayout(FlowLayout.CENTER, 5, 2));
		filterPanel.add(getFilterButton());
		JButton resetButton = new JButton(MessageBundle.getMessage("angal.common.reset.btn"));
		resetButton.setMnemonic(MessageBundle.getMnemonic("angal.common.reset.btn.key"));
		resetButton.addActionListener(e -> resetFilters());
		filterPanel.add(resetButton);

		return filterPanel;
	}
	
	/**
	 * This method initializes getRowCounterPanel 
	 * 
	 * @return rowCounterPanel  (JPanel)
	 */
	private JPanel  getRowCounterPanel() {
		
		JPanel rowCounterPanel = new JPanel();
		
		rowCounterPanel.setLayout(new BoxLayout(rowCounterPanel, BoxLayout.Y_AXIS));
		JPanel label1Panel = new JPanel(new FlowLayout(FlowLayout.CENTER));
		rowCounter = new JLabel(MessageBundle.getMessage("angal.patvac.rowcounter"));
		label1Panel.add(rowCounter, null);
		rowCounterPanel.add(label1Panel);
		return rowCounterPanel;
	}

	/**
	 * This method initializes jAgeFromTextField
	 *
	 * @return javax.swing.JTextField
	 */
	private VoLimitedTextField getJAgeFromTextField() {
		if (jAgeFromTextField == null) {
			jAgeFromTextField = new VoLimitedTextField(3, 2);
			jAgeFromTextField.setText("");
			jAgeFromTextField.setMinimumSize(new Dimension(100, 50));
			ageFrom = null;
			jAgeFromTextField.addFocusListener(new FocusListener() {

				@Override
				public void focusLost(FocusEvent e) {
					String text = jAgeFromTextField.getText().trim();
					if (text.isEmpty()) {
						ageFrom = null;
						return;
					}
					try {
						int val = Integer.parseInt(text);
						if (val < 0 || val > 200) {
							jAgeFromTextField.setText("");
							ageFrom = null;
							MessageDialog.error(null, "angal.patvac.insertvalidage");
						} else {
							ageFrom = val;
						}
					} catch (NumberFormatException ex) {
						jAgeFromTextField.setText("");
						ageFrom = null;
					}
				}

				@Override
				public void focusGained(FocusEvent e) {
				}
			});
		}
		return jAgeFromTextField;
	}

	/**
	 * This method initializes jTextField
	 *
	 * @return javax.swing.JTextField
	 */
	private VoLimitedTextField getJAgeToTextField() {
		if (jAgeToTextField == null) {
			jAgeToTextField = new VoLimitedTextField(3, 2);
			jAgeToTextField.setText("");
			jAgeToTextField.setMaximumSize(new Dimension(100, 50));
			ageTo = null;
			jAgeToTextField.addFocusListener(new FocusListener() {

				@Override
				public void focusLost(FocusEvent e) {
					String text = jAgeToTextField.getText().trim();
					if (text.isEmpty()) {
						ageTo = null;
						return;
					}
					try {
						int val = Integer.parseInt(text);
						if (val < 0 || val > 200) {
							jAgeToTextField.setText("");
							ageTo = null;
							MessageDialog.error(null, "angal.patvac.insertvalidage");
						} else {
							ageTo = val;
						}
					} catch (NumberFormatException ex) {
						jAgeToTextField.setText("");
						ageTo = null;
					}
				}

				@Override
				public void focusGained(FocusEvent e) {
				}
			});
		}
		return jAgeToTextField;
	}

	private boolean validateAndSyncAgeFields() {
		String fromText = jAgeFromTextField != null ? jAgeFromTextField.getText().trim() : "";
		String toText = jAgeToTextField != null ? jAgeToTextField.getText().trim() : "";

		if (fromText.isEmpty()) {
			ageFrom = null;
		} else {
			try {
				int val = Integer.parseInt(fromText);
				if (val < 0 || val > 200) {
					MessageDialog.error(null, "angal.patvac.insertvalidage");
					jAgeFromTextField.setText("");
					ageFrom = null;
					return false;
				}
				ageFrom = val;
			} catch (NumberFormatException ex) {
				MessageDialog.error(null, "angal.patvac.insertvalidage");
				jAgeFromTextField.setText("");
				ageFrom = null;
				return false;
			}
		}

		if (toText.isEmpty()) {
			ageTo = null;
		} else {
			try {
				int val = Integer.parseInt(toText);
				if (val < 0 || val > 200) {
					MessageDialog.error(null, "angal.patvac.insertvalidage");
					jAgeToTextField.setText("");
					ageTo = null;
					return false;
				}
				ageTo = val;
			} catch (NumberFormatException ex) {
				MessageDialog.error(null, "angal.patvac.insertvalidage");
				jAgeToTextField.setText("");
				ageTo = null;
				return false;
			}
		}

		if (ageFrom != null && ageTo != null && ageFrom > ageTo) {
			MessageDialog.error(null, "angal.patvac.agefrommustbelowerthanageto");
			return false;
		}

		return true;
	}
	
	
	/**
	 * This method initializes getComboVaccineTypes	
	 * 	
	 * @return vaccineTypeComboBox (jComboBox)	
	 */
	private JComboBox getComboVaccineTypes() {
		if (vaccineTypeComboBox == null) {
			vaccineTypeComboBox = new JComboBox();
			vaccineTypeComboBox.setPreferredSize(new Dimension(200, 30));
			vaccineTypeComboBox.addItem(new VaccineType("", MessageBundle.getMessage("angal.patvac.allvaccinetype")));

			List<VaccineType> types = null;
			try {
				types = vaccineTypeBrowserManager.getVaccineType();
			} catch (OHServiceException e1) {
				OHServiceExceptionUtil.showMessages(e1);
			}
			if (types != null) {
				for (VaccineType elem : types) {
					vaccineTypeComboBox.addItem(elem);
				}
			}

			vaccineTypeComboBox.addActionListener(actionEvent -> {
				vaccineComboBox.removeAllItems();
				getComboVaccines();
			});
		}
		return vaccineTypeComboBox;
	}

	/**
	 * This method initializes comboVaccine.
	 * It used to display available vaccine  
     *
	 * @return vaccineComboBox (JComboBox)
	 */
	private JComboBox getComboVaccines() {
		if (vaccineComboBox == null) {
			vaccineComboBox = new JComboBox();
			vaccineComboBox.setPreferredSize(new Dimension(200, 30));
		}

		List<Vaccine> allVac = null;
		vaccineComboBox.addItem(new Vaccine("", MessageBundle.getMessage("angal.patvac.allvaccine"), new VaccineType("", "")));
		try {
			if (((VaccineType) vaccineTypeComboBox.getSelectedItem()).getDescription().equals(MessageBundle.getMessage("angal.patvac.allvaccinetype"))) {
				allVac = vaccineBrowserManager.getVaccine();
			} else {
				allVac = vaccineBrowserManager.getVaccine(((VaccineType) vaccineTypeComboBox.getSelectedItem()).getCode());
			}
		} catch (OHServiceException e) {
			OHServiceExceptionUtil.showMessages(e);
		}

		if (allVac != null) {
			for (Vaccine elem : allVac) {
				vaccineComboBox.addItem(elem);
			}
		}
		return vaccineComboBox;
	}

	private Component getDateFilterPanel() {
		if (dateFilterPanel == null) {
			dateFilterPanel = new JPanel(new SpringLayout());
			dateFilterPanel.add(new JLabel(MessageBundle.getMessage("angal.common.datefrom.label")));
			if (!GeneralData.ENHANCEDSEARCH) {
				dateFrom = new GoodDateChooser(LocalDate.now().minusWeeks(1));
			} else {
				dateFrom = new GoodDateChooser(LocalDate.now());
			}
			dateFilterPanel.add(dateFrom);
			dateFilterPanel.add(new JLabel(MessageBundle.getMessage("angal.common.dateto.label")));
			dateTo = new GoodDateChooser(LocalDate.now());
			dateFilterPanel.add(dateTo);
			SpringUtilities.makeCompactGrid(dateFilterPanel, 2, 2, 5, 5, 5, 5);
		}
		return dateFilterPanel;
	}

	/**
	 * This method initializes filterButton, which is the button that performs
	 * the filtering and calls the methods to refresh the Table
	 * 
	 * @return filterButton (JButton)
	 */
	private JButton getFilterButton() {
		if (filterButton == null) {
			filterButton = new JButton(MessageBundle.getMessage("angal.common.search.btn"));
			filterButton.setMnemonic(MessageBundle.getMnemonic("angal.common.search.btn.key"));
			filterButton.addActionListener(actionEvent -> {

				String vaccineTypeCode = ((VaccineType) vaccineTypeComboBox.getSelectedItem()).getCode();
				String vaccineCode = ((Vaccine) vaccineComboBox.getSelectedItem()).getCode();

				if (vaccineTypeComboBox.getSelectedItem().toString().equalsIgnoreCase(MessageBundle.getMessage("angal.patvac.allvaccinetype"))) {
					vaccineTypeCode = null;
				}
				if (vaccineComboBox.getSelectedItem().toString().equalsIgnoreCase(MessageBundle.getMessage("angal.patvac.allvaccine"))) {
					vaccineCode = null;
				}
				char sex;
				if (radiof.isSelected()) {
					sex = 'F';
				} else {
					if (radiom.isSelected()) {
						sex = 'M';
					} else {
						sex = 'A';
					}
				}

				if (!validateAndSyncAgeFields()) {
					return;
				}

				if (dateFrom.getDate() == null) {
					MessageDialog.error(null, "angal.patvac.pleaseinsertvaliddatefrom");
					return;
				}

				if (dateTo.getDate() == null) {
					MessageDialog.error(null, "angal.patvac.pleaseinsertvaliddateto");
					return;
				}
				currentPage = 0;
				loadPage(0);
			});
		}
		return filterButton;
	}

	/**
	 * This method initializes jTable, that contains the information about the
	 * patient's vaccines
	 *
	 * @return jTable (JTable)
	 */
	private JTable getJTable() {
		if (jTable == null) {
			model = new PatVacBrowsingModel();
			jTable = new JTable(model);
			TableColumnModel columnModel = jTable.getColumnModel();
			if (GeneralData.PATIENTVACCINEEXTENDED) {
				columnModel.getColumn(0).setMinWidth(pColumnWidth[0]);
				columnModel.getColumn(1).setMinWidth(pColumnWidth[1]);
				columnModel.getColumn(2).setMinWidth(pColumnWidth[2]);
				columnModel.getColumn(3).setMinWidth(pColumnWidth[3]);
				columnModel.getColumn(4).setMinWidth(pColumnWidth[4]);
				columnModel.getColumn(5).setMinWidth(pColumnWidth[5]);
				columnModel.getColumn(6).setMinWidth(pColumnWidth[6]);
				columnModel.getColumn(7).setMinWidth(pColumnWidth[7]);
			} else {
				columnModel.getColumn(0).setMinWidth(pColumnWidth[0]);
				columnModel.getColumn(1).setMaxWidth(pColumnWidth[2]);
				columnModel.getColumn(2).setMinWidth(pColumnWidth[3]);
				columnModel.getColumn(3).setMinWidth(pColumnWidth[4]);
				columnModel.getColumn(4).setMinWidth(pColumnWidth[5]);
				if (columnsVisible.length > 7 && columnsVisible[7] && columnModel.getColumnCount() > 5) {
					columnModel.getColumn(5).setMinWidth(pColumnWidth[7]);
				}
			}
		}
		return jTable;
	}
	
	/**
	 * This class defines the model for the Table
	 */
	class PatVacBrowsingModel extends DefaultTableModel {

		private static final long serialVersionUID = 1L;

		public PatVacBrowsingModel() {
			try {
				lPatVac = patVacManager.getPatientVaccine(!GeneralData.ENHANCEDSEARCH);
			} catch (OHServiceException e) {
				lPatVac = null;
				OHServiceExceptionUtil.showMessages(e);
			}
		}

		public PatVacBrowsingModel(String vaccineTypeCode, String vaccineCode, LocalDateTime dateFrom, LocalDateTime dateTo, char sex, Integer ageFrom, Integer ageTo) {
			try {
				lPatVac = patVacManager.getPatientVaccine(vaccineTypeCode, vaccineCode, dateFrom, dateTo, sex, ageFrom, ageTo);
			} catch (OHServiceException e) {
				lPatVac = null;
				OHServiceExceptionUtil.showMessages(e);
			}
		}

		@Override
		public int getRowCount() {
			if (lPatVac == null) {
				return 0;
			}
			return lPatVac.size();
		}
		
		@Override
		public String getColumnName(int c) {
			return pColumns[getNumber(c)];
		}

		@Override
		public int getColumnCount() {
			int c = 0;
			for (boolean b : columnsVisible) {
				if (b) {
					c++;
				}
			}
			return c;
		}

		/**
		 * This method converts a column number in the table 
		 * to the right number in the data.
		 */
		protected int getNumber(int col) {
			// right number to return
			int n = col;
			int i = 0;
			do {
				if (!columnsVisible[i]) {
					n++;
				}
				i++;
			} while (i < n);
			// If we are on an invisible column,
			// we have to go one step further
			while (!columnsVisible[n]) {
				n++;
			}
			return n;
		}
	    
		@Override
		public Object getValueAt(int r, int c) {
			PatientVaccine patVac = lPatVac.get(r);
			if (c == -1) {
				return patVac;
			} else if (getNumber(c) == 0) {
				return patVac.getPatient().getCode();
			} else if (getNumber(c) == 1) {
				return patVac.getPatient().getName();
			} else if (getNumber(c) == 2) {
				return patVac.getPatSex();
			} else if (getNumber(c) == 3) {
				return patVac.getPatAge();
			} else if (getNumber(c) == 4) {
				return patVac.getVaccineDate().format(DATE_FORMATTER);
			} else if (getNumber(c) == 5) {
				return patVac.getVaccine().getDescription();
			} else if (getNumber(c) == 6) {
				return patVac.getVaccine().getVaccineType().getDescription();
			}else if (getNumber(c)==7){
				return patVac.getVillage();
			}
			return null;
		}

		@Override
		public boolean isCellEditable(int arg0, int arg1) {
			return false;
		}
	
	}

	private void updateRowCounter() {
		rowCounter.setText(rowCounterText + lPatVac.size());
	}

	/**
	 * This method initializes the patient search filter panel.Allows searching by patient name or code.
	 */
	private JPanel getPatientFilterPanel() {
		JPanel patientFilterPanel = new JPanel();
		patientFilterPanel.setLayout(new BoxLayout(patientFilterPanel, BoxLayout.Y_AXIS));
		patientFilterPanel.setBorder(BorderFactory.createTitledBorder(
				MessageBundle.getMessage("angal.patvac.filter.patient")));

		JPanel labelPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
		labelPanel.add(new JLabel(MessageBundle.getMessage("angal.patvac.filter.patient.nameorcode")));
		patientFilterPanel.add(labelPanel);

		JPanel fieldPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
		patientSearchField = new JTextField(15);
		patientSearchField.setToolTipText(MessageBundle.getMessage("angal.patvac.filter.patient.tooltip"));
		patientSearchField.addActionListener(e -> {
			currentPage = 0;
			loadPage(0);
		});
		fieldPanel.add(patientSearchField);
		patientFilterPanel.add(fieldPanel);

		return patientFilterPanel;
	}

	/**
	 * This method initializes the village filter panel. Allows filtering by village.
	 */
	private JPanel getVillageFilterPanel() {
		JPanel villageFilterPanel = new JPanel();
		villageFilterPanel.setLayout(new BoxLayout(villageFilterPanel, BoxLayout.Y_AXIS));
		villageFilterPanel.setBorder(BorderFactory.createTitledBorder(
				MessageBundle.getMessage("angal.patvac.filter.village")));

		JPanel labelPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
		labelPanel.add(new JLabel(MessageBundle.getMessage("angal.patvac.filter.village")));
		villageFilterPanel.add(labelPanel);

		JPanel fieldPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
		villageFilterField = new JTextField(15);
		villageFilterField.setToolTipText(MessageBundle.getMessage("angal.patvac.filter.village.tooltip"));
		villageFilterField.addActionListener(e -> {
			currentPage = 0;
			loadPage(0);
		});
		fieldPanel.add(villageFilterField);
		villageFilterPanel.add(fieldPanel);

		return villageFilterPanel;
	}

	/**
	 * Resets all filters to their default values.
	 */
	private void resetFilters() {
		if (patientSearchField != null) {
			patientSearchField.setText("");
		}
		if (villageFilterField != null) {
			villageFilterField.setText("");
		}
		dateFrom.setDate(LocalDate.now().minusWeeks(1));
		dateTo.setDate(LocalDate.now());
		ageFrom = null;
		ageTo = null;
		if (jAgeFromTextField != null) {
			jAgeFromTextField.setText("");
		}
		if (jAgeToTextField != null) {
			jAgeToTextField.setText("");
		}
		vaccineTypeComboBox.setSelectedIndex(0);
		vaccineComboBox.removeAllItems();
		getComboVaccines();
		radiof.setSelected(false);
		radiom.setSelected(false);
		if (radioa != null) {
			radioa.setSelected(true);
		}
		currentPage = 0;
		loadPage(0);
	}

}