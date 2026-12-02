package coreUtils.library.views;

import androidx.annotation.NonNull;

public final class Paging {
	
	private final int pageSize;
	private int currentPage;
	
	public Paging(int pageSize) {
		this.pageSize = Math.max(1, pageSize);
	}
	
	public int pageSize() {
		return pageSize;
	}
	
	public int currentPage() {
		return currentPage;
	}
	
	public int offset() {
		return currentPage * pageSize;
	}
	
	public int nextPage() {
		return ++currentPage;
	}
	
	public void reset() {
		currentPage = 0;
	}
	
	public boolean hasMore(int totalCount) {
		return offset() + pageSize < totalCount;
	}
	
	@NonNull
	public Paging copy() {
		Paging p = new Paging(pageSize);
		p.currentPage = currentPage;
		return p;
	}
}
