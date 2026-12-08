package com.acertainbookstore.client.tests;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import com.acertainbookstore.business.Book;
import com.acertainbookstore.business.BookCopy;
import com.acertainbookstore.business.SingleLockConcurrentCertainBookStore;
import com.acertainbookstore.business.ImmutableStockBook;
import com.acertainbookstore.business.StockBook;
import com.acertainbookstore.business.TwoLevelLockingConcurrentCertainBookStore;
import com.acertainbookstore.client.BookStoreHTTPProxy;
import com.acertainbookstore.client.StockManagerHTTPProxy;
import com.acertainbookstore.interfaces.BookStore;
import com.acertainbookstore.interfaces.StockManager;
import com.acertainbookstore.utils.BookStoreConstants;
import com.acertainbookstore.utils.BookStoreException;

/**
 * {@link BookStoreTest} tests the {@link BookStore} interface.
 *
 * @see BookStore
 */
public class BookStoreTest {

	/** The Constant TEST_ISBN. */
	private static final int TEST_ISBN = 3044560;

	/** The Constant NUM_COPIES. */
	private static final int NUM_COPIES = 5;

	/** The local test. */
	private static boolean localTest = true;

	/** Single lock test */
	private static boolean singleLock = false;

	/** Concurrency parameter */
	private static final int CONCURRENCY_PARAM = 5000;


	/** The store manager. */
	private static StockManager storeManager;

	/** The client. */
	private static BookStore client;

	/**
	 * Sets the up before class.
	 */
	@BeforeClass
	public static void setUpBeforeClass() {
		try {
			String localTestProperty = System.getProperty(BookStoreConstants.PROPERTY_KEY_LOCAL_TEST);
			localTest = (localTestProperty != null) ? Boolean.parseBoolean(localTestProperty) : localTest;

			String singleLockProperty = System.getProperty(BookStoreConstants.PROPERTY_KEY_SINGLE_LOCK);
			singleLock = (singleLockProperty != null) ? Boolean.parseBoolean(singleLockProperty) : singleLock;

			if (localTest) {
				if (singleLock) {
					SingleLockConcurrentCertainBookStore store = new SingleLockConcurrentCertainBookStore();
					storeManager = store;
					client = store;
				} else {
					TwoLevelLockingConcurrentCertainBookStore store = new TwoLevelLockingConcurrentCertainBookStore();
					storeManager = store;
					client = store;
				}
			} else {
				storeManager = new StockManagerHTTPProxy("http://localhost:8081/stock");
				client = new BookStoreHTTPProxy("http://localhost:8081");
			}

			storeManager.removeAllBooks();
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	/**
	 * Helper method to add some books.
	 *
	 * @param isbn
	 *            the isbn
	 * @param copies
	 *            the copies
	 * @throws BookStoreException
	 *             the book store exception
	 */
	public void addBooks(int isbn, int copies) throws BookStoreException {
		Set<StockBook> booksToAdd = new HashSet<StockBook>();
		StockBook book = new ImmutableStockBook(isbn, "Test of Thrones", "George RR Testin'", (float) 10, copies, 0, 0,
				0, false);
		booksToAdd.add(book);
		storeManager.addBooks(booksToAdd);
	}

	/**
	 * Helper method to get the default book used by initializeBooks.
	 *
	 * @return the default book
	 */
	public StockBook getDefaultBook() {
		return new ImmutableStockBook(TEST_ISBN, "Harry Potter and JUnit", "JK Unit", (float) 10, NUM_COPIES, 0, 0, 0,
				false);
	}

	/**
	 * Method to add a book, executed before every test case is run.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Before
	public void initializeBooks() throws BookStoreException {
		Set<StockBook> booksToAdd = new HashSet<StockBook>();
		booksToAdd.add(getDefaultBook());
		storeManager.addBooks(booksToAdd);
	}

	/**
	 * Method to clean up the book store, execute after every test case is run.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@After
	public void cleanupBooks() throws BookStoreException {
		storeManager.removeAllBooks();
	}

	/**
	 * Tests basic buyBook() functionality.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void testBuyAllCopiesDefaultBook() throws BookStoreException {
		// Set of books to buy
		Set<BookCopy> booksToBuy = new HashSet<BookCopy>();
		booksToBuy.add(new BookCopy(TEST_ISBN, NUM_COPIES));

		// Try to buy books
		client.buyBooks(booksToBuy);

		List<StockBook> listBooks = storeManager.getBooks();
		assertTrue(listBooks.size() == 1);
		StockBook bookInList = listBooks.get(0);
		StockBook addedBook = getDefaultBook();

		assertTrue(bookInList.getISBN() == addedBook.getISBN() && bookInList.getTitle().equals(addedBook.getTitle())
				&& bookInList.getAuthor().equals(addedBook.getAuthor()) && bookInList.getPrice() == addedBook.getPrice()
				&& bookInList.getNumSaleMisses() == addedBook.getNumSaleMisses()
				&& bookInList.getAverageRating() == addedBook.getAverageRating()
				&& bookInList.getNumTimesRated() == addedBook.getNumTimesRated()
				&& bookInList.getTotalRating() == addedBook.getTotalRating()
				&& bookInList.isEditorPick() == addedBook.isEditorPick());
	}

	/**
	 * Tests that books with invalid ISBNs cannot be bought.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void testBuyInvalidISBN() throws BookStoreException {
		List<StockBook> booksInStorePreTest = storeManager.getBooks();

		// Try to buy a book with invalid ISBN.
		HashSet<BookCopy> booksToBuy = new HashSet<BookCopy>();
		booksToBuy.add(new BookCopy(TEST_ISBN, 1)); // valid
		booksToBuy.add(new BookCopy(-1, 1)); // invalid

		// Try to buy the books.
		try {
			client.buyBooks(booksToBuy);
			fail();
		} catch (BookStoreException ex) {
			;
		}

		List<StockBook> booksInStorePostTest = storeManager.getBooks();

		// Check pre and post state are same.
		assertTrue(booksInStorePreTest.containsAll(booksInStorePostTest)
				&& booksInStorePreTest.size() == booksInStorePostTest.size());
	}

	/**
	 * Tests that books can only be bought if they are in the book store.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void testBuyNonExistingISBN() throws BookStoreException {
		List<StockBook> booksInStorePreTest = storeManager.getBooks();

		// Try to buy a book with ISBN which does not exist.
		HashSet<BookCopy> booksToBuy = new HashSet<BookCopy>();
		booksToBuy.add(new BookCopy(TEST_ISBN, 1)); // valid
		booksToBuy.add(new BookCopy(100000, 10)); // invalid

		// Try to buy the books.
		try {
			client.buyBooks(booksToBuy);
			fail();
		} catch (BookStoreException ex) {
			;
		}

		List<StockBook> booksInStorePostTest = storeManager.getBooks();

		// Check pre and post state are same.
		assertTrue(booksInStorePreTest.containsAll(booksInStorePostTest)
				&& booksInStorePreTest.size() == booksInStorePostTest.size());
	}

	/**
	 * Tests that you can't buy more books than there are copies.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void testBuyTooManyBooks() throws BookStoreException {
		List<StockBook> booksInStorePreTest = storeManager.getBooks();

		// Try to buy more copies than there are in store.
		HashSet<BookCopy> booksToBuy = new HashSet<BookCopy>();
		booksToBuy.add(new BookCopy(TEST_ISBN, NUM_COPIES + 1));

		try {
			client.buyBooks(booksToBuy);
			fail();
		} catch (BookStoreException ex) {
			;
		}

		List<StockBook> booksInStorePostTest = storeManager.getBooks();
		assertTrue(booksInStorePreTest.containsAll(booksInStorePostTest)
				&& booksInStorePreTest.size() == booksInStorePostTest.size());
	}

	/**
	 * Tests that you can't buy a negative number of books.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void testBuyNegativeNumberOfBookCopies() throws BookStoreException {
		List<StockBook> booksInStorePreTest = storeManager.getBooks();

		// Try to buy a negative number of copies.
		HashSet<BookCopy> booksToBuy = new HashSet<BookCopy>();
		booksToBuy.add(new BookCopy(TEST_ISBN, -1));

		try {
			client.buyBooks(booksToBuy);
			fail();
		} catch (BookStoreException ex) {
			;
		}

		List<StockBook> booksInStorePostTest = storeManager.getBooks();
		assertTrue(booksInStorePreTest.containsAll(booksInStorePostTest)
				&& booksInStorePreTest.size() == booksInStorePostTest.size());
	}

	/**
	 * Tests that all books can be retrieved.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void testGetBooks() throws BookStoreException {
		Set<StockBook> booksAdded = new HashSet<StockBook>();
		booksAdded.add(getDefaultBook());

		Set<StockBook> booksToAdd = new HashSet<StockBook>();
		booksToAdd.add(new ImmutableStockBook(TEST_ISBN + 1, "The Art of Computer Programming", "Donald Knuth",
				(float) 300, NUM_COPIES, 0, 0, 0, false));
		booksToAdd.add(new ImmutableStockBook(TEST_ISBN + 2, "The C Programming Language",
				"Dennis Ritchie and Brian Kerninghan", (float) 50, NUM_COPIES, 0, 0, 0, false));

		booksAdded.addAll(booksToAdd);

		storeManager.addBooks(booksToAdd);

		// Get books in store.
		List<StockBook> listBooks = storeManager.getBooks();

		// Make sure the lists equal each other.
		assertTrue(listBooks.containsAll(booksAdded) && listBooks.size() == booksAdded.size());
	}

	/**
	 * Tests that a list of books with a certain feature can be retrieved.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void testGetCertainBooks() throws BookStoreException {
		Set<StockBook> booksToAdd = new HashSet<StockBook>();
		booksToAdd.add(new ImmutableStockBook(TEST_ISBN + 1, "The Art of Computer Programming", "Donald Knuth",
				(float) 300, NUM_COPIES, 0, 0, 0, false));
		booksToAdd.add(new ImmutableStockBook(TEST_ISBN + 2, "The C Programming Language",
				"Dennis Ritchie and Brian Kerninghan", (float) 50, NUM_COPIES, 0, 0, 0, false));

		storeManager.addBooks(booksToAdd);

		// Get a list of ISBNs to retrieved.
		Set<Integer> isbnList = new HashSet<Integer>();
		isbnList.add(TEST_ISBN + 1);
		isbnList.add(TEST_ISBN + 2);

		// Get books with that ISBN.
		List<Book> books = client.getBooks(isbnList);

		// Make sure the lists equal each other
		assertTrue(books.containsAll(booksToAdd) && books.size() == booksToAdd.size());
	}

	/**
	 * Tests that books cannot be retrieved if ISBN is invalid.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void testGetInvalidIsbn() throws BookStoreException {
		List<StockBook> booksInStorePreTest = storeManager.getBooks();

		// Make an invalid ISBN.
		HashSet<Integer> isbnList = new HashSet<Integer>();
		isbnList.add(TEST_ISBN); // valid
		isbnList.add(-1); // invalid

		HashSet<BookCopy> booksToBuy = new HashSet<BookCopy>();
		booksToBuy.add(new BookCopy(TEST_ISBN, -1));

		try {
			client.getBooks(isbnList);
			fail();
		} catch (BookStoreException ex) {
			;
		}

		List<StockBook> booksInStorePostTest = storeManager.getBooks();
		assertTrue(booksInStorePreTest.containsAll(booksInStorePostTest)
				&& booksInStorePreTest.size() == booksInStorePostTest.size());
	}

	/**
	 * Test1: Tests that no conflicting writes are being made
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void test1AtomicWrites() throws BookStoreException, InterruptedException {

		storeManager.removeAllBooks();
		Set<StockBook> booksToAdd = new HashSet<StockBook>();
		booksToAdd.add(new ImmutableStockBook(TEST_ISBN + 1, "The Art of Computer Programming", "Donald Knuth",
				(float) 300, CONCURRENCY_PARAM, 0, 0, 0, false));
		booksToAdd.add(new ImmutableStockBook(TEST_ISBN + 2, "The C Programming Language",
				"Dennis Ritchie and Brian Kerninghan", (float) 50, CONCURRENCY_PARAM, 0, 0, 0, false));

		Set<StockBook> booksAdded = new HashSet<StockBook>();
		booksAdded.addAll(booksToAdd);

		storeManager.addBooks(booksToAdd);

		Set<BookCopy> booksToBuy = new HashSet<BookCopy>();
		booksToBuy.add(new BookCopy(TEST_ISBN + 1, 1));
		booksToBuy.add(new BookCopy(TEST_ISBN + 2, 1));

		AtomicBoolean threadFailed = new AtomicBoolean(false);
		int threadCount = 2;
		CountDownLatch ready = new CountDownLatch(threadCount);
		CountDownLatch start = new CountDownLatch(1);

		// C1 thread that buys NUM_COPIES times
		Thread C1Thread = new Thread(() -> {
			ready.countDown();
			try {
				start.await();
				for (int i = 0; i < CONCURRENCY_PARAM; i++) {
					client.buyBooks(booksToBuy);
					}
			} catch (BookStoreException | InterruptedException e) {
				threadFailed.set(true);
			}
		});

		// C2 thread that adds copies NUM_COPIES times
		Thread C2Thread = new Thread(() -> {
			ready.countDown();
			try {
				start.await();
				for (int i = 0; i < CONCURRENCY_PARAM; i++) {
					storeManager.addCopies(booksToBuy);
				}
			} catch (BookStoreException | InterruptedException e) {
				threadFailed.set(true);
			}
		});

		// await both threads to be done
		C1Thread.start();
		C2Thread.start();
		ready.await();
		start.countDown();
		C1Thread.join();
		C2Thread.join();
		assertFalse(threadFailed.get());

		// that the set ends with CONCURRENCY_PARAM in stock
		List<StockBook> listBooks = storeManager.getBooks();
		assertTrue(listBooks.containsAll(booksAdded) && listBooks.size() == booksAdded.size());
		for  (StockBook book : listBooks) {
            assertEquals(CONCURRENCY_PARAM, book.getNumCopies());
		}
	}

	/**
	 * Test2: Tests that all snapshots gotten by getBooks are consistent
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void test2ConsistentSnapshots() throws BookStoreException, InterruptedException {
		Set<StockBook> booksAdded = new HashSet<StockBook>();
		booksAdded.add(getDefaultBook());

		Set<StockBook> booksToAdd = new HashSet<StockBook>();
		booksToAdd.add(new ImmutableStockBook(TEST_ISBN + 1, "The Art of Computer Programming", "Donald Knuth",
				(float) 300, NUM_COPIES, 0, 0, 0, false));
		booksToAdd.add(new ImmutableStockBook(TEST_ISBN + 2, "The C Programming Language",
				"Dennis Ritchie and Brian Kerninghan", (float) 50, NUM_COPIES, 0, 0, 0, false));

		booksAdded.addAll(booksToAdd);

		storeManager.addBooks(booksToAdd);

		Set<BookCopy> booksToBuy = new HashSet<BookCopy>();
		booksToBuy.add(new BookCopy(TEST_ISBN, 1));
		booksToBuy.add(new BookCopy(TEST_ISBN + 1, 1));
		booksToBuy.add(new BookCopy(TEST_ISBN + 2, 1));

		AtomicBoolean threadFailed = new AtomicBoolean(false);
		AtomicBoolean stopWriter = new AtomicBoolean(false);
		int threadCount = 2;
		CountDownLatch ready = new CountDownLatch(threadCount);
		CountDownLatch start = new CountDownLatch(1);

		// C1 thread that buys and then adds
		Thread C1Thread = new Thread(() -> {
			ready.countDown();
			try {
				start.await();
                while (!stopWriter.get()) {
					client.buyBooks(booksToBuy);
					storeManager.addCopies(booksToBuy);
				}
            } catch (BookStoreException | InterruptedException e) {
				threadFailed.set(true);
			}

		});

		// C2 thread that calls getbooks ensuring that all books have the same number of copies
		// and its either NUM_COPIES or NUM_COPIES -1
		// repeat a number of times
		Thread C2Thread = new Thread(() -> {
			ready.countDown();
			try {
				start.await();
                for  (int i = 0; i < CONCURRENCY_PARAM; i++) {
					List<StockBook> listBooks = storeManager.getBooks();
					assertTrue(listBooks.containsAll(booksAdded) && listBooks.size() == booksAdded.size());
					Integer copiesInSnapshot = null;
					for  (StockBook book : listBooks) {
						if (copiesInSnapshot == null) {
							copiesInSnapshot = book.getNumCopies();
							assertTrue(copiesInSnapshot == NUM_COPIES ||  copiesInSnapshot == NUM_COPIES - 1 );
						} else {
							assertEquals((int) copiesInSnapshot,book.getNumCopies());
						}
					}
				}
            }  catch (BookStoreException | InterruptedException e) {
				threadFailed.set(true);
			}
		});

		// when C2 is done, C1 can be killed
		C1Thread.start();
		C2Thread.start();
		ready.await();
		start.countDown();
		C2Thread.join();
		stopWriter.set(true);
		C1Thread.join();
		assertFalse(threadFailed.get());
	}

	/**
	 * Test3: Duplicate buy books
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void test3DuplicateBuyBooks() throws BookStoreException, InterruptedException {
		Set<BookCopy> booksToBuy = new HashSet<BookCopy>();
		booksToBuy.add(new BookCopy(TEST_ISBN, 1));

		AtomicBoolean threadFailed = new AtomicBoolean(false);
		AtomicInteger success = new AtomicInteger(0);
		AtomicInteger failed = new AtomicInteger(0);
		int threadCount = CONCURRENCY_PARAM;
		CountDownLatch ready = new CountDownLatch(threadCount);
		CountDownLatch start = new CountDownLatch(1);

		Runnable worker = () -> {
			ready.countDown();
			try {
                start.await();
				client.buyBooks(booksToBuy);
				success.incrementAndGet();
            } catch (BookStoreException e) {
				failed.incrementAndGet();
			} catch (InterruptedException e) {
				threadFailed.set(true);
			}
		};

		// start and run all threads
		List<Thread> threads = new ArrayList<Thread>();
		for (int i = 1; i <= threadCount; i++) {
			Thread thread = new Thread(worker);
			threads.add(thread);
			thread.start();
		}

		ready.await();
		start.countDown();

		for  (Thread thread : threads) {
			thread.join();
		}

		assertFalse(threadFailed.get());
		// assert number of success is min of threadcount and num copies
		Integer expectedSuccess = Math.min(threadCount, NUM_COPIES);
		assertEquals(expectedSuccess.intValue(), success.get());

		// assert number of fails is max of 0 and threadcount - num_copies
		Integer expectedFailed = Math.max(0, threadCount - NUM_COPIES);
		assertEquals(expectedFailed.intValue(), failed.get());

		// assert num copies left is max of 0 and numcopies - thread count
		Integer expectedLeft = Math.max(0, NUM_COPIES - threadCount);
		List<StockBook> listBooks = storeManager.getBooks();
		assertTrue(listBooks.size() == 1);
		StockBook bookInList = listBooks.get(0);
		assertEquals(bookInList.getISBN(), TEST_ISBN);
		assertEquals(expectedLeft.intValue(), bookInList.getNumCopies());
	}

	/**
	 * Test4: Duplicate addbook
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void test4DuplicateAddBooks() throws BookStoreException, InterruptedException {
		storeManager.removeAllBooks();
		Set<StockBook> booksToAdd = new HashSet<StockBook>();
		booksToAdd.add(new ImmutableStockBook(TEST_ISBN + 1, "The Art of Computer Programming", "Donald Knuth",
				(float) 300, NUM_COPIES, 0, 0, 0, false));

		AtomicBoolean threadFailed = new AtomicBoolean(false);
		AtomicInteger success = new AtomicInteger(0);
		AtomicInteger failed = new AtomicInteger(0);
		int threadCount = CONCURRENCY_PARAM;
		CountDownLatch ready = new CountDownLatch(threadCount);
		CountDownLatch start = new CountDownLatch(1);

		Runnable worker = () -> {
			ready.countDown();
			try {
				start.await();
				storeManager.addBooks(booksToAdd);
				success.incrementAndGet();
			} catch (BookStoreException e) {
				failed.incrementAndGet();
			} catch (InterruptedException e) {
				threadFailed.set(true);
			}
		};

		// start and run all threads
		List<Thread> threads = new ArrayList<Thread>();
		for (int i = 1; i <= threadCount; i++) {
			Thread thread = new Thread(worker);
			threads.add(thread);
			thread.start();
		}

		ready.await();
		start.countDown();

		for  (Thread thread : threads) {
			thread.join();
		}

		assertFalse(threadFailed.get());
		assertEquals(1, success.get());
		assertEquals(CONCURRENCY_PARAM - 1, failed.get());


		List<StockBook> listBooks = storeManager.getBooks();
		assertEquals(1, listBooks.size());
		StockBook bookInList = listBooks.get(0);
		assertEquals(TEST_ISBN + 1, bookInList.getISBN());
		assertEquals(NUM_COPIES, bookInList.getNumCopies());
	}

	/**
	 * Test5: Duplicate addbookCopies
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@Test
	public void test5DuplicateAddCopies() throws BookStoreException, InterruptedException {
		Set<BookCopy> booksToAdd = new HashSet<BookCopy>();
		booksToAdd.add(new BookCopy(TEST_ISBN, 1));

		AtomicBoolean threadFailed = new AtomicBoolean(false);
		int threadCount = CONCURRENCY_PARAM;
		CountDownLatch ready = new CountDownLatch(threadCount);
		CountDownLatch start = new CountDownLatch(1);

		Runnable worker = () -> {
			ready.countDown();
			try {
				start.await();
				storeManager.addCopies(booksToAdd);
			} catch (BookStoreException | InterruptedException e) {
				threadFailed.set(true);
			}
		};

		// start and run all threads
		List<Thread> threads = new ArrayList<Thread>();
		for (int i = 1; i <= threadCount; i++) {
			Thread thread = new Thread(worker);
			threads.add(thread);
			thread.start();
		}

		ready.await();
		start.countDown();

		for  (Thread thread : threads) {
			thread.join();
		}

		assertFalse(threadFailed.get());
		List<StockBook> listBooks = storeManager.getBooks();
		assertEquals(1, listBooks.size());
		StockBook bookInList = listBooks.get(0);
		assertEquals(TEST_ISBN, bookInList.getISBN());
		assertEquals(NUM_COPIES + CONCURRENCY_PARAM, bookInList.getNumCopies());

	}

	/**
	 * Tear down after class.
	 *
	 * @throws BookStoreException
	 *             the book store exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws BookStoreException {
		storeManager.removeAllBooks();

		if (!localTest) {
			((BookStoreHTTPProxy) client).stop();
			((StockManagerHTTPProxy) storeManager).stop();
		}
	}
}
