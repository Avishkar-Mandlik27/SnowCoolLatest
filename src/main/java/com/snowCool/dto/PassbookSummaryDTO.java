package com.snowCool.dto;

public class PassbookSummaryDTO {
	
	String name;
	Integer openingBalance;
	Integer closingBalance;
	public String getName() {
		return name;
	}
	public void setName(String name) {
		this.name = name;
	}
	public Integer getOpeningBalance() {
		return openingBalance;
	}
	public void setOpeningBalance(Integer openingBalance) {
		this.openingBalance = openingBalance;
	}
	public Integer getClosingBalance() {
		return closingBalance;
	}
	public void setClosingBalance(Integer closingBalance) {
		this.closingBalance = closingBalance;
	}
	public PassbookSummaryDTO() {
		super();
		// TODO Auto-generated constructor stub
	}
	public PassbookSummaryDTO(String name, Integer openingBalance, Integer closingBalance) {
		super();
		this.name = name;
		this.openingBalance = openingBalance;
		this.closingBalance = closingBalance;
	}

	
}
