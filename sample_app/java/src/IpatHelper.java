import java.util.Arrays;
import java.util.List;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.ptr.IntByReference;

public class IpatHelper {

	//DLLのインスタンスを取得する
	private IpatHelperInvoker m_iPatHelperInvoker = null;

	//DLL関数呼び出しインターフェース
	private interface IpatHelperInvoker extends Library {

		public int Login(String iNetId, String id, String password, String pars);
		public int Logout();
		public int Deposit(int depositValue, short retryCount);
		public int Withdraw(short retryCount);
		public int GetPurchaseData(ST_PURCHASE_DATA_INTERNAL purchaseData);
		// JNA は Structure を既定でポインタ渡しする(取得に使った構造体をそのまま渡す)
		public void ReleasePurchaseData(ST_PURCHASE_DATA_INTERNAL purchaseData);
		// 開催年(usYear)は unsigned short。byte で渡すと 2020 が切り詰められるため short で受ける。
		public int GetBetInstance(short place, byte raceNo,
				short year, byte month, byte day, byte houshiki,
				byte shikibetsu, int kingaku, String kaime, ST_BET_DATA betData);
		public int Bet(ST_BET_DATA[] betData, short betCount, short waitMilliSeconds);
		public int SetAutoDepositFlag(boolean enable, int depositValue, short confirmTimeout);
		public int GetBetInstanceWin5(int kingaku, short year,
				byte month, byte day, String kaime, ST_BET_DATA_WIN5 betData);
		// DLL側は構造体の値渡し。JNAの既定はポインタ渡しのため ByValue で受ける(x86では必須)
		public int BetWin5(ST_BET_DATA_WIN5.ByValue betData, short waitMilliSeconds);
		public int BetWin5Auto(byte mode, String axisUmaban, short betCount,
				int kingaku, short year, byte month, byte day);
		public int GetOdds(short place, byte raceNo, byte shikibetsu, ST_ODDS_DATA_INTERNAL oddsData);
		public void ReleaseOddsData(ST_ODDS_DATA_INTERNAL oddsData);
		public int GetRaceCard(short place, byte raceNo, ST_RACECARD_DATA_INTERNAL raceCardData);
		public void ReleaseRaceCardData(ST_RACECARD_DATA_INTERNAL raceCardData);
		public int GetNotice(ST_NOTICE_DATA_INTERNAL noticeData);
		public void ReleaseNoticeData(ST_NOTICE_DATA_INTERNAL noticeData);
		public int GetPurchaseSummary(ST_PURCHASE_DATA_INTERNAL purchaseData);
		public int GetReceiptNumbers(int[] receiptNo, int capacity, IntByReference count);
		public int GetLastResult(ST_LAST_RESULT_INTERNAL result);
		public void SetLogCallback(LogCallback callback, int minLevel);
	}

	// DLL内部のログを受け取るコールバック。
	// 入出金はサーバがエラーコードを返さないため、失敗の原因を知る唯一の手段になる。
	// 注意: コールバックはDLL内部ロックを保持したまま呼ばれるため、
	// この中から本クラスのAPIを呼び返さないこと(デッドロックする)。
	// またログイン中は中央・地方の2スレッドから同時に呼ばれる。
	public interface LogCallback extends com.sun.jna.Callback {
		void invoke(int level, Pointer message);
	}

	// JNAへ渡したコールバックはGCされるとクラッシュするため参照を保持する
	private LogCallback m_logCallback = null;

	//開催
	public class Kaisai{
		public static final int KAISAI_SAPPORO = 0;
		public static final int KAISAI_HAKODATE = 1;
		public static final int KAISAI_FUKUSHIMA = 2;
		public static final int KAISAI_NIIGATA = 3;
		public static final int KAISAI_TOKYO = 4;
		public static final int KAISAI_NAKAYAMA = 5;
		public static final int KAISAI_CHUKYO	 = 6;
		public static final int KAISAI_KYOTO = 7;
		public static final int KAISAI_HANSHIN = 8;
		public static final int KAISAI_KOKURA = 9;

		public static final int KAISAI_SONODA = 10;
		public static final int KAISAI_HIMEJI = 11;
		public static final int KAISAI_NAGOYA = 12;
		public static final int KAISAI_MONBETSU = 13;
		public static final int KAISAI_MORIOKA = 14;
		public static final int KAISAI_MIZUSAWA = 15;
		public static final int KAISAI_URAWA = 16;
		public static final int KAISAI_FUNABASHI = 17;
		public static final int KAISAI_OI = 18;
		public static final int KAISAI_KAWASAKI = 19;
		public static final int KAISAI_KASAMATSU = 20;
		public static final int KAISAI_KANAZAWA = 21;
		public static final int KAISAI_KOCHI = 22;
		public static final int KAISAI_SAGA = 23;
		
		public static final int KAISAI_LONGCHAMP = 24;
		public static final int KAISAI_SHATIN = 25;
		public static final int KAISAI_SANTAANITA = 26;
		public static final int KAISAI_DEAUVILE = 27;
		public static final int KAISAI_CHURCHILLDOWNS = 28;
		public static final int KAISAI_ABDULAZIZ = 29;
		public static final int KAISAI_ASCOT = 30;
		public static final int KAISAI_BELMONTPARK = 31;
	}

	//方式
	public class Houshiki{
		public static final int HOUSHIKI_NORMAL	 = 0;
		public static final int HOUSHIKI_FORMATION	 = 1;
		public static final int HOUSHIKI_BOX = 2;
		public static final int HOUSHIKI_WHEEL_1ST = 3;          // 軸1頭ながし(1着流し)/馬連・ワイド・枠連/三連複軸1頭/三連単1着。買い目「軸-相手」
		public static final int HOUSHIKI_WHEEL_2ND = 4;          // 2着ながし(馬単・三連単)。買い目「軸-相手」
		public static final int HOUSHIKI_WHEEL_3RD = 5;          // 3着ながし(三連単)。買い目「軸-相手」
		public static final int HOUSHIKI_WHEEL_1ST_2ND = 6;      // 軸2頭ながし(三連複)/1・2着ながし(三連単)
		public static final int HOUSHIKI_WHEEL_1ST_3RD = 7;      // 1・3着ながし(三連単)。買い目「1着軸-相手-3着軸」
		public static final int HOUSHIKI_WHEEL_2ND_3RD = 8;      // 2・3着ながし(三連単)。買い目「相手-2着軸-3着軸」
		public static final int HOUSHIKI_WHEEL_MULTI_AXIS1 = 9;  // 軸1頭ながしマルチ(馬単・三連単)。買い目「軸-相手」
		public static final int HOUSHIKI_WHEEL_MULTI_AXIS2 = 10; // 軸2頭ながしマルチ(三連単)。買い目「軸-軸-相手」
	}

	//式別
	public class Shikibetsu{
		public static final int SHIKIBETSU_WIN = 1;
		public static final int SHIKIBETSU_PLACE = 2;
		public static final int SHIKIBETSU_BRACKETQUINELLA = 3;
		public static final int SHIKIBETSU_QUINELLA = 4;
		public static final int SHIKIBETSU_QUINELLAPLACE = 5;
		public static final int SHIKIBETSU_EXACTA = 6;
		public static final int SHIKIBETSU_TRIO = 7;
		public static final int SHIKIBETSU_TRIFECTA = 8;
	}

	//オッズ状態
	public class OddsStatus{
		public static final int ODDS_STATUS_NORMAL = 0;
		public static final int ODDS_STATUS_CANCEL = 1;
		public static final int ODDS_STATUS_UNACQUIRED = 2;
	}

	//レースの発売状態 (ST_RACECARD_DATA.raceStatus)
	//UNKNOWN が 0 でないのは、0 が「発売中」でありゼロ初期化と区別する必要があるため。
	public class RaceStatus{
		public static final byte RACE_STATUS_ON_SALE = 0;
		public static final byte RACE_STATUS_CLOSED = 1;
		public static final byte RACE_STATUS_CANCELED = 2;
		public static final byte RACE_STATUS_BEFORE_SALE = 3;
		public static final byte RACE_STATUS_UNKNOWN = (byte)0xFF;
	}

	//馬券購入日タイプ
	public class DayType{
		public static final int DAYTYPE_TODAY = 1;
		public static final int DAYTYPE_BEFORE = 2;
	}

	//購入フラグ
	public class BetFlag{
		public static final int BETFLAG_NORMAL = 0;
		public static final int BETFLAG_WIN5 = 1;
		public static final int BETFLAG_INTERNAL = 2;
	}

	//購入ステータス
	public class DecisionFlag{
		// その明細を解析できなかった。受付ごと取得できなかった場合はこの明細が1件だけ入り、
		// 受付の金額(kingaku / payout)は 0 になる。
		public static final int DECISIONFLAG_PARSE_FAILED = 0;
		public static final int DECISIONFLAG_DEFAULT = 1;
		public static final int DECISIONFLAG_NORMAL = 2;
		public static final int DECISIONFLAG_DEADLINE = 3;
		public static final int DECISIONFLAG_CANCEL = 4;
		public static final int DECISIONFLAG_FLATMATESCANCEL = 5;
		public static final int DECISIONFLAG_HIT = 6;
		public static final int DECISIONFLAG_MISS = 7;
		public static final int DECISIONFLAG_BACK = 8;
		public static final int DECISIONFLAG_PARTCANCEL = 9;
		public static final int DECISIONFLAG_INVALID = 10;
		public static final int DECISIONFLAG_SALECANCEL = 11;
	}

	//曜日
	public class WeekDay{
		public static final int WEEKDAY_SUNDAY = 1;
		public static final int WEEKDAY_MONDAY = 2;
		public static final int WEEKDAY_TUESDAY = 3;
		public static final int WEEKDAY_WEDNESDAY = 4;
		public static final int WEEKDAY_THURSDAY = 5;
		public static final int WEEKDAY_FRIDAY = 6;
		public static final int WEEKDAY_SATURDAY = 7;
	}

	//定数
	public class Constant{
		public static final int DEPOSIT_DEFAULT_VALUE = 1000;
		public static final int DEFAULT_CONFIRM_TIMEOUT = 10000;
		public static final int DEFAULT_RETRY_COUNT = 10;
	}

	//戻り値
	public class ReturnValue{
		public static final int SUCCESS = 1;
		public static final int UNSUCCESS = 2;
		public static final int FAILED_CHUOU  = 4;
		public static final int FAILED_CHIHOU = 8;
		public static final int FAILED_COMMUNICATE_CHUOU = 16;
		public static final int FAILED_COMMUNICATE_CHIHOU  = 32;
		// サービス時間外(FAILED_CHUOU / FAILED_CHIHOU と併せて立つ)。
		// 投票受付時間外が最も多い原因で、即座に再試行しても必ず失敗する。
		public static final int FAILED_OUT_OF_SERVICE = 64;
		// 結果不明(他の失敗フラグと併せて立つ)。購入・入出金が成立している可能性があるため、
		// 購入履歴と残高を確認するまで再実行しないこと。
		public static final int RESULT_UNKNOWN = 128;
		// 途中で失敗したが一部の馬券は購入済み(他の失敗フラグと併せて立つ)。
		// 同じ買い目をそのまま渡し直すと二重に購入する。件数は GetLastResult で確認できる。
		public static final int PARTIALLY_PURCHASED = 256;
	}

	//ログレベル
	public class LogLevel{
		public static final int LOG_LEVEL_TRACE = 0;
		public static final int LOG_LEVEL_INFO = 1;
		public static final int LOG_LEVEL_WARN = 2;
		public static final int LOG_LEVEL_ERROR = 3;
	}

	//WIN5の購入方式(BetWin5Auto)
	public class Win5AutoMode{
		public static final int WIN5_AUTO_SELECT = 2;   // セレクト: 軸馬を指定し、残りはサーバが選ぶ
		public static final int WIN5_AUTO_RANDOM = 3;   // ランダム: すべてサーバが選ぶ
	}

	// 馬券情報(詳細)
	public static class ST_TICKET_DATA_DETAIL  extends Structure {
		
		@Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("decisionFlag", "betFlag", "kaisai", 
            		"raceNo", "week", "method", "type", "horseNo", "multi");
        }
		
		public byte decisionFlag;
		public byte betFlag;
		public short kaisai;
		public byte raceNo;
		public byte week;
		public byte method;
		public byte type;
		public int[] horseNo;
		public byte multi;

		public ST_TICKET_DATA_DETAIL()
		{
			decisionFlag = 0;
			betFlag = 0;
			kaisai = 0;
			raceNo = 0;
			week = 0;
			method = 0;
			type = 0;
			horseNo = new int[5];
			multi = 0;
		}

		public static int GetSize(){
			return 32;
		}
	};
	
	// 馬券詳細情報リスト(内部使用)
	public static class ST_TICKET_DATA_DETAIL_LIST_INTERNAL  extends Structure {
		
		@Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("detailDataList");
        }
		
		public ST_TICKET_DATA_DETAIL[] detailDataList; 

		public ST_TICKET_DATA_DETAIL_LIST_INTERNAL(Pointer sourcePointer, int detailCount) {
	        super(sourcePointer);
	        detailDataList = new ST_TICKET_DATA_DETAIL[detailCount];
	        read();
	    }
	};
	
	// 馬券情報(内部使用)
	public static class ST_TICKET_DATA_INTERNAL  extends Structure {
		
		@Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("dayFlag", "receiptNo", "hour", 
            		"minute", "kingaku", "payout", "detailCount", "detailData");
        }
		
		public byte dayFlag;
		public byte receiptNo;
		public byte hour;
		public byte minute;
		public int kingaku;
		public int payout;
		public int detailCount;
		public Pointer detailData; 

		public ST_TICKET_DATA_INTERNAL()
		{
			dayFlag = 0;
			receiptNo = 0;
			hour = 0;
			minute = 0;
			kingaku = 0;
			payout = 0;
			detailCount = 0;
			detailData = null;
		}

		public static int GetSize(){
			return 24;
		}
	};
	
	// 馬券情報リスト(内部使用)
	public static class ST_TICKET_DATA_LIST_INTERNAL  extends Structure {
		
		@Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("ticketList");
        }
		
		public ST_TICKET_DATA_INTERNAL[] ticketList; 

		public ST_TICKET_DATA_LIST_INTERNAL(Pointer sourcePointer, int ticketCount) {
	        super(sourcePointer);
	        ticketList = new ST_TICKET_DATA_INTERNAL[ticketCount];
	        read();
	    }
	};
	
	//購入情報(内部使用)
	public static class ST_PURCHASE_DATA_INTERNAL extends Structure {

		@Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("remainBetCount", "balance",
            		"dayPurchase", "dayHaraimodosi", "totalPurchase", "totalHaraimodosi", "ticketCount", "ticketData");
        }

		public short remainBetCount;
		public int balance;
		public int dayPurchase;
		public int dayHaraimodosi;
		public int totalPurchase;
		public int totalHaraimodosi;
		public int ticketCount;
		public Pointer ticketData; 

		public ST_PURCHASE_DATA_INTERNAL()
		{
			remainBetCount = 0;
			balance = 0;
			dayPurchase = 0;
			dayHaraimodosi = 0;
			totalPurchase = 0;
			totalHaraimodosi = 0;
			ticketCount = 0;
			ticketData = null ;
		}

    }
	
	// 会場ごとの処理結果(ネイティブ側が直接書き込む領域)
	public static class ST_VENUE_RESULT_INTERNAL extends Structure {

		@Override
		protected List<String> getFieldOrder() {
			return Arrays.asList("httpStatus", "betCount", "betAmount", "errorCode", "errorMessage");
		}

		public int httpStatus;
		public int betCount;
		public int betAmount;
		public byte[] errorCode = new byte[16];
		public byte[] errorMessage = new byte[512];
	}

	// 直前に呼び出したAPIの結果(ネイティブ側が直接書き込む領域)
	public static class ST_LAST_RESULT_INTERNAL extends Structure {

		@Override
		protected List<String> getFieldOrder() {
			return Arrays.asList("chuou", "chihou", "international");
		}

		public ST_VENUE_RESULT_INTERNAL chuou;
		public ST_VENUE_RESULT_INTERNAL chihou;
		public ST_VENUE_RESULT_INTERNAL international;
	}

	// 会場ごとの処理結果
	public static class ST_VENUE_RESULT {

		public int httpStatus = 0;         // 最後に受信した応答のHTTPステータス(受信していなければ0)
		public int betCount = 0;           // 購入が確定した件数(渡した順に先頭からこの件数までが購入済み)
		public int betAmount = 0;          // 購入が確定した金額の合計(円)
		public String errorCode = "";      // I-PATのエラーコード(無ければ空文字)
		public String errorMessage = "";   // I-PATのエラーメッセージ(無ければ空文字)
	}

	// 直前に呼び出したAPIの結果
	public static class ST_LAST_RESULT {

		public ST_VENUE_RESULT chuou = new ST_VENUE_RESULT();          // 中央競馬(WIN5を含む)
		public ST_VENUE_RESULT chihou = new ST_VENUE_RESULT();         // 地方競馬
		public ST_VENUE_RESULT international = new ST_VENUE_RESULT();  // 海外競馬の購入
	}

	// 馬券情報
	public static class ST_TICKET_DATA {
		
		public byte dayFlag;
		public byte receiptNo;	// 符号付きのため 128 以上は負になり、256 以上は 0 になる(正確な番号は GetReceiptNumbers で取得する)
		public byte hour;
		public byte minute;
		public int kingaku;
		public int payout;
		public int detailCount;
		public ST_TICKET_DATA_DETAIL[] detailData; 

		public ST_TICKET_DATA()
		{
			dayFlag = 0;
			receiptNo = 0;
			hour = 0;
			minute = 0;
			kingaku = 0;
			payout = 0;
			detailCount = 0;
			detailData = null;
		}
	};
	
	//購入情報
	public static class ST_PURCHASE_DATA {

		public short remainBetCount;
		public int balance;
		public int dayPurchase;
		public int dayHaraimodosi;
		public int totalPurchase;
		public int totalHaraimodosi;
		public int ticketCount;
		public ST_TICKET_DATA[] ticketData; 

		public ST_PURCHASE_DATA()
		{
			remainBetCount = 0;
			balance = 0;
			dayPurchase = 0;
			dayHaraimodosi = 0;
			totalPurchase = 0;
			totalHaraimodosi = 0;
			ticketCount = 0;
			ticketData = null ;
		}
    }

	//買い目データ
	public static class ST_BET_DATA extends Structure {

		@Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("place", "raceNo",  "youbi", "kaikata", "shikibetsu", "kingaku", "umabanNo", "totalAmount", "multi");
        }

		public short place;
		public byte raceNo;
		public byte youbi;
		public byte kaikata;
		public byte shikibetsu;
		public int kingaku;
		public int[] umabanNo;
		public int totalAmount;
		public byte multi; // マルチかどうか(0:通常 1:マルチ)

		public ST_BET_DATA() {
			place = 0;
			raceNo = 0;
			youbi = 0;
			kaikata = 0;
			shikibetsu = 0;
			kingaku = 0;
			umabanNo = new int[3];
			totalAmount = 0;
			multi = 0;
		}
	}

	//買い目データ(Win5)
	public static class ST_BET_DATA_WIN5 extends Structure {

		@Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("kingaku", "youbi", "umabanNo");
        }

		public int kingaku;
		public byte youbi;
		public int[] umabanNo;

		public ST_BET_DATA_WIN5() {
			kingaku = 0;
			youbi = 0;
			umabanNo = new int[5];
		}

		// 値渡し用の ByValue 内部クラス
		public static class ByValue extends ST_BET_DATA_WIN5 implements Structure.ByValue {}
	}

	// オッズ明細
	public static class ST_ODDS_DETAIL extends Structure {

		@Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("type", "horse1", "horse2", "horse3", "status", "odds", "oddsHigh");
        }

		public byte type;      // 式別(Shikibetsu)
		public byte horse1;    // 馬番/枠番1
		public byte horse2;    // 馬番/枠番2(単勝・複勝は0)
		public byte horse3;    // 馬番3(三連複・三連単のみ、それ以外0)
		public byte status;    // 0:通常 1:発売中止 2:オッズ未取得
		public int odds;       // オッズ×10(複勝・ワイドは下限)
		public int oddsHigh;   // 複勝・ワイドの上限×10(それ以外0)

		public ST_ODDS_DETAIL() {
			type = 0;
			horse1 = 0;
			horse2 = 0;
			horse3 = 0;
			status = 0;
			odds = 0;
			oddsHigh = 0;
		}

		public static int GetSize(){
			return 16;
		}
	};

	// オッズ明細リスト(内部使用)
	public static class ST_ODDS_DETAIL_LIST_INTERNAL extends Structure {

		@Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("detailList");
        }

		public ST_ODDS_DETAIL[] detailList;

		public ST_ODDS_DETAIL_LIST_INTERNAL(Pointer sourcePointer, int detailCount) {
	        super(sourcePointer);
	        detailList = new ST_ODDS_DETAIL[detailCount];
	        read();
	    }
	};

	// オッズ情報(内部使用)
	public static class ST_ODDS_DATA_INTERNAL extends Structure {

		@Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("place", "raceNo", "oddsTime", "detailCount", "detailData");
        }

		public short place;
		public byte raceNo;
		public byte[] oddsTime;
		public int detailCount;
		public Pointer detailData;

		public ST_ODDS_DATA_INTERNAL() {
			place = 0;
			raceNo = 0;
			oddsTime = new byte[8];
			detailCount = 0;
			detailData = null;
		}

	};

	// オッズ情報
	public static class ST_ODDS_DATA {

		public short place;
		public byte raceNo;
		public String oddsTime;
		public int detailCount;
		public ST_ODDS_DETAIL[] oddsDetail;

		public ST_ODDS_DATA() {
			place = 0;
			raceNo = 0;
			oddsTime = "";
			detailCount = 0;
			oddsDetail = null;
		}
	}

	// 出走馬明細
	public static class ST_ENTRY_DETAIL extends Structure {

		@Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("wakuban", "umaban", "horseName", "sex", "age",
            		"weightStatus", "weight", "weightDiffCode", "weightDiff", "apprentice",
            		"jockeyName", "burden", "trainerName", "winPopular", "winOddsStatus", "winOdds",
            		"placeOddsStatus", "placeOddsLow", "placeOddsHigh");
        }

		public byte wakuban;         // 枠番
		public byte umaban;          // 馬番
		public byte[] horseName;     // 馬名(UTF-8)
		public byte[] sex;           // 性別(UTF-8)
		public byte age;             // 年齢
		public byte weightStatus;    // 0:通常 1:未発表 2:出走取消 3:計量不能
		public short weight;         // 馬体重(kg)
		public byte weightDiffCode;  // 増減符号(0:なし 1:増 2:減 3:増減なし 7:初出走 8:前計不)
		public short weightDiff;     // 増減量(kg)
		public byte apprentice;      // 見習騎手コード
		public byte[] jockeyName;    // 騎手名(UTF-8)
		public short burden;         // 斤量×10
		public byte[] trainerName;   // 調教師名(UTF-8)
		public short winPopular;     // 単勝人気
		public byte winOddsStatus;   // 0:通常 1:発売中止 2:未取得
		public int winOdds;          // 単勝オッズ×10
		public byte placeOddsStatus; // 0:通常 1:発売中止 2:未取得
		public int placeOddsLow;     // 複勝オッズ下限×10
		public int placeOddsHigh;    // 複勝オッズ上限×10

		public ST_ENTRY_DETAIL() {
			wakuban = 0;
			umaban = 0;
			horseName = new byte[64];
			sex = new byte[8];
			age = 0;
			weightStatus = 0;
			weight = 0;
			weightDiffCode = 0;
			weightDiff = 0;
			apprentice = 0;
			jockeyName = new byte[48];
			burden = 0;
			trainerName = new byte[48];
			winPopular = 0;
			winOddsStatus = 0;
			winOdds = 0;
			placeOddsStatus = 0;
			placeOddsLow = 0;
			placeOddsHigh = 0;
		}

		public static int GetSize(){
			return 204;
		}
	};

	// 出走馬明細リスト(内部使用)
	public static class ST_ENTRY_DETAIL_LIST_INTERNAL extends Structure {

		@Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("entryList");
        }

		public ST_ENTRY_DETAIL[] entryList;

		public ST_ENTRY_DETAIL_LIST_INTERNAL(Pointer sourcePointer, int entryCount) {
	        super(sourcePointer);
	        entryList = new ST_ENTRY_DETAIL[entryCount];
	        read();
	    }
	};

	// 出馬表情報(内部使用)
	public static class ST_RACECARD_DATA_INTERNAL extends Structure {

		@Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("place", "raceNo", "oddsTime", "entryCount", "entryData", "raceName", "deadline", "raceStatus");
        }

		public short place;
		public byte raceNo;
		public byte[] oddsTime;
		public int entryCount;
		public Pointer entryData;
		public byte[] raceName;
		// この構造体はネイティブ側が直接書き込む領域のため、順序・型 (getFieldOrder 含む) が
		// DLL 側の ST_RACECARD_DATA と一致していないとメモリ破壊になる。
		public byte[] deadline;
		public byte raceStatus;

		public ST_RACECARD_DATA_INTERNAL() {
			place = 0;
			raceNo = 0;
			oddsTime = new byte[8];
			entryCount = 0;
			entryData = null;
			raceName = new byte[128];
			deadline = new byte[8];
			raceStatus = RaceStatus.RACE_STATUS_UNKNOWN;
		}

	};

	// 出馬表情報
	public static class ST_RACECARD_DATA {

		public short place;
		public byte raceNo;
		public String oddsTime;
		public int entryCount;
		public ST_ENTRY_DETAIL[] entries;
		public String raceName;
		public String deadline;   // 発売締切時刻 "HH:MM"(取得不可時は空文字)
		public byte raceStatus;   // 発売状態 (RACE_STATUS_*)

		public ST_RACECARD_DATA() {
			place = 0;
			raceNo = 0;
			oddsTime = "";
			entryCount = 0;
			entries = null;
			raceName = "";
			deadline = "";
			raceStatus = RaceStatus.RACE_STATUS_UNKNOWN;
		}
	}

	// お知らせ一覧の1件(ネイティブ側が直接書き込む領域)
	public static class ST_NOTICE_ITEM_INTERNAL extends Structure {

		@Override
		protected List<String> getFieldOrder() {
			return Arrays.asList("title", "date", "url", "icon", "color");
		}

		public byte[] title;
		public byte[] date;
		public byte[] url;
		public byte[] icon;
		public byte[] color;

		public ST_NOTICE_ITEM_INTERNAL() {
			title = new byte[512];
			date = new byte[64];
			url = new byte[1024];
			icon = new byte[128];
			color = new byte[32];
		}

	};

	// お知らせ一覧(内部使用)。連続配置された ST_NOTICE_ITEM の配列をまとめて読み出す
	public static class ST_NOTICE_ITEM_LIST_INTERNAL extends Structure {

		@Override
		protected List<String> getFieldOrder() {
			return Arrays.asList("itemList");
		}

		public ST_NOTICE_ITEM_INTERNAL[] itemList;

		public ST_NOTICE_ITEM_LIST_INTERNAL(Pointer sourcePointer, int itemCount) {
			super(sourcePointer);
			itemList = new ST_NOTICE_ITEM_INTERNAL[itemCount];
			read();
		}
	};

	// お知らせ情報(ネイティブ側が直接書き込む領域)。
	// 順序・型 (getFieldOrder 含む) が DLL 側の ST_NOTICE_DATA と一致していないとメモリ破壊になる。
	public static class ST_NOTICE_DATA_INTERNAL extends Structure {

		@Override
		protected List<String> getFieldOrder() {
			return Arrays.asList("message", "noticeNo", "noticeType", "itemCount", "itemData");
		}

		public byte[] message;
		public byte[] noticeNo;
		public byte[] noticeType;
		public int itemCount;
		public Pointer itemData;

		public ST_NOTICE_DATA_INTERNAL() {
			message = new byte[2048];
			noticeNo = new byte[16];
			noticeType = new byte[8];
			itemCount = 0;
			itemData = null;
		}

	};

	// お知らせ一覧の1件
	public static class ST_NOTICE_ITEM {

		public String title;    // タイトル
		public String date;     // 日付テキスト
		public String url;      // リンクURL
		public String icon;     // アイコンファイル名
		public String color;    // 日付表示色

		public ST_NOTICE_ITEM() {
			title = "";
			date = "";
			url = "";
			icon = "";
			color = "";
		}
	}

	// お知らせ情報
	public static class ST_NOTICE_DATA {

		public String message;          // 強制表示お知らせ本文(無い場合は空文字)
		public String noticeNo;         // お知らせ番号
		public String noticeType;       // お知らせ種別
		public int itemCount;           // お知らせ一覧の件数
		public ST_NOTICE_ITEM[] items;  // お知らせ一覧

		public ST_NOTICE_DATA() {
			message = "";
			noticeNo = "";
			noticeType = "";
			itemCount = 0;
			items = null;
		}
	}

	//コンストラクタ
	@SuppressWarnings("deprecation")
	public IpatHelper()
	{
		//ライブラリのロード
		if(Platform.is64Bit() == true) {
			m_iPatHelperInvoker = (IpatHelperInvoker)Native.loadLibrary(".\\library\\x64\\IpatHelper.dll", IpatHelperInvoker.class);
		}else {
			m_iPatHelperInvoker = (IpatHelperInvoker)Native.loadLibrary(".\\library\\x86\\IpatHelper.dll", IpatHelperInvoker.class);
		}
	}

	//ログイン
	public int Login(String iNetId, String id, String password, String pars) {

		return m_iPatHelperInvoker.Login(iNetId, id, password, pars);
	}
	
	//ログアウト
	public int Logout() {

		return m_iPatHelperInvoker.Logout();
	}

	//入金
	public int Deposit(int depositValue, int retryCount) {

		return m_iPatHelperInvoker.Deposit(depositValue, (short)retryCount);
	}

	public int Deposit(int depositValue) {

		return Deposit(depositValue, Constant.DEFAULT_RETRY_COUNT);
	}

	//出金
	public int Withdraw(int retryCount) {

		return m_iPatHelperInvoker.Withdraw((short)retryCount);
	}

	public int Withdraw() {

		return Withdraw(Constant.DEFAULT_RETRY_COUNT);
	}

	//購入状況取得
	public int GetPurchaseData(ST_PURCHASE_DATA purchaseData) {

		ST_PURCHASE_DATA_INTERNAL tempPurchase = new ST_PURCHASE_DATA_INTERNAL();
		tempPurchase.remainBetCount = 0;
		tempPurchase.balance = 0;
		tempPurchase.dayPurchase = 0;
		tempPurchase.dayHaraimodosi = 0;
		tempPurchase.totalPurchase = 0;
		tempPurchase.totalHaraimodosi = 0;
		tempPurchase.ticketCount = 0;
		tempPurchase.ticketData = null;
		
		int returnValue = m_iPatHelperInvoker.GetPurchaseData(tempPurchase);
		if ((returnValue & 1) != 1) {
			m_iPatHelperInvoker.ReleasePurchaseData(tempPurchase);
			return returnValue;
		}

		purchaseData.remainBetCount = tempPurchase.remainBetCount;
		purchaseData.balance = tempPurchase.balance;
		purchaseData.dayPurchase = tempPurchase.dayPurchase;
		purchaseData.dayHaraimodosi = tempPurchase.dayHaraimodosi;
		purchaseData.totalPurchase = tempPurchase.totalPurchase;
		purchaseData.totalHaraimodosi = tempPurchase.totalHaraimodosi;
		purchaseData.ticketCount = tempPurchase.ticketCount;
		purchaseData.ticketData = new ST_TICKET_DATA[tempPurchase.ticketCount];
		
		if(tempPurchase.ticketCount <= 0) {
			m_iPatHelperInvoker.ReleasePurchaseData(tempPurchase);
			return returnValue;
		}
		
		// ポインターから馬券情報リストを取得する
		ST_TICKET_DATA_LIST_INTERNAL ticketDataList = new ST_TICKET_DATA_LIST_INTERNAL(tempPurchase.ticketData, tempPurchase.ticketCount);

		for (int i = 0; i < tempPurchase.ticketCount; i++){

			purchaseData.ticketData[i] = new ST_TICKET_DATA();
			purchaseData.ticketData[i].dayFlag = ticketDataList.ticketList[i].dayFlag;
			purchaseData.ticketData[i].receiptNo = ticketDataList.ticketList[i].receiptNo;
			purchaseData.ticketData[i].hour = ticketDataList.ticketList[i].hour;
			purchaseData.ticketData[i].minute = ticketDataList.ticketList[i].minute;
			purchaseData.ticketData[i].kingaku = ticketDataList.ticketList[i].kingaku;
			purchaseData.ticketData[i].payout = ticketDataList.ticketList[i].payout;
			purchaseData.ticketData[i].detailCount = ticketDataList.ticketList[i].detailCount;
			purchaseData.ticketData[i].detailData = new ST_TICKET_DATA_DETAIL[ticketDataList.ticketList[i].detailCount];

			if(ticketDataList.ticketList[i].detailCount <= 0) {
			m_iPatHelperInvoker.ReleasePurchaseData(tempPurchase);
				return returnValue;
			}
			
			// ポインターから馬券情報リストを取得する
			ST_TICKET_DATA_DETAIL_LIST_INTERNAL detailDataList = new ST_TICKET_DATA_DETAIL_LIST_INTERNAL(ticketDataList.ticketList[i].detailData, ticketDataList.ticketList[i].detailCount);

			for (int j = 0; j < ticketDataList.ticketList[i].detailCount; j++){
				purchaseData.ticketData[i].detailData[j] = detailDataList.detailDataList[j];
			}
		}

		// データの複製が終わったら、取得と同時にネイティブ側のメモリを解放する
		m_iPatHelperInvoker.ReleasePurchaseData(tempPurchase);

		return returnValue;
	}

	//残高・購入可能件数・当日/累計の金額だけを取得する(馬券の明細を取得しないため短時間で終わる)
	public int GetPurchaseSummary(ST_PURCHASE_DATA purchaseData) {

		ST_PURCHASE_DATA_INTERNAL tempPurchase = new ST_PURCHASE_DATA_INTERNAL();

		int returnValue = m_iPatHelperInvoker.GetPurchaseSummary(tempPurchase);

		purchaseData.remainBetCount = tempPurchase.remainBetCount;
		purchaseData.balance = tempPurchase.balance;
		purchaseData.dayPurchase = tempPurchase.dayPurchase;
		purchaseData.dayHaraimodosi = tempPurchase.dayHaraimodosi;
		purchaseData.totalPurchase = tempPurchase.totalPurchase;
		purchaseData.totalHaraimodosi = tempPurchase.totalHaraimodosi;
		purchaseData.ticketCount = 0;
		purchaseData.ticketData = new ST_TICKET_DATA[0];

		return returnValue;
	}

	//直前の GetPurchaseData の受付番号を取得する(通信は行わない)。取得できない場合は空の配列。
	//i 番目が ticketData[i] の受付番号で、256 以上の番号も取得できる
	public int[] GetReceiptNumbers() {

		// まず件数だけを受け取り、必要な大きさの配列を用意してから取得し直す
		IntByReference count = new IntByReference(0);
		int returnValue = m_iPatHelperInvoker.GetReceiptNumbers(null, 0, count);
		if ((returnValue & ReturnValue.SUCCESS) == 0 || count.getValue() <= 0) {
			return new int[0];
		}

		int[] receiptNumbers = new int[count.getValue()];
		returnValue = m_iPatHelperInvoker.GetReceiptNumbers(receiptNumbers, receiptNumbers.length, count);
		if ((returnValue & ReturnValue.SUCCESS) == 0) {
			return new int[0];
		}

		return Arrays.copyOf(receiptNumbers, count.getValue());
	}

	//直前に呼び出したAPIの詳しい結果を取得する(通信は行わない)。
	//通信を伴うAPIを呼び出すたびに初期化されるため、失敗した直後に呼び出すこと
	public int GetLastResult(ST_LAST_RESULT result) {

		ST_LAST_RESULT_INTERNAL tempResult = new ST_LAST_RESULT_INTERNAL();

		int returnValue = m_iPatHelperInvoker.GetLastResult(tempResult);

		result.chuou = ToVenueResult(tempResult.chuou);
		result.chihou = ToVenueResult(tempResult.chihou);
		result.international = ToVenueResult(tempResult.international);

		return returnValue;
	}

	private static ST_VENUE_RESULT ToVenueResult(ST_VENUE_RESULT_INTERNAL source) {

		ST_VENUE_RESULT venue = new ST_VENUE_RESULT();
		venue.httpStatus = source.httpStatus;
		venue.betCount = source.betCount;
		venue.betAmount = source.betAmount;
		venue.errorCode = Utf8ToString(source.errorCode);
		venue.errorMessage = Utf8ToString(source.errorMessage);
		return venue;
	}

	//ベットインスタンス取得
	public int GetBetInstance(int place, int raceNo,
			int year, int month, int day, int houshiki,
			int shikibetsu, int kingaku, String kaime, ST_BET_DATA betData) {

		return m_iPatHelperInvoker.GetBetInstance((short)place, (byte)raceNo, (short)year,
				(byte)month,(byte) day, (byte)houshiki, (byte)shikibetsu, kingaku, kaime, betData);
	}

	//投票
	public int Bet(ST_BET_DATA[] betData, int betCount, int waitMilliSeconds) {
		return m_iPatHelperInvoker.Bet(betData, (short)betCount , (short)waitMilliSeconds);
	}

	//自動入金機能設定
	public int SetAutoDepositFlag(boolean enable, int depositValue, int confirmTimeout) {
		return m_iPatHelperInvoker.SetAutoDepositFlag(enable, depositValue, (short)confirmTimeout);
	}

	//ベットインスタンス取得(Win5)
	public int GetBetInstanceWin5(int kingaku, int year,
			int month, int day, String kaime, ST_BET_DATA_WIN5 betData) {
		return m_iPatHelperInvoker.GetBetInstanceWin5(kingaku, (short)year, (byte)month, (byte)day, kaime, betData);
	}

	//投票(Win5)
	public int BetWin5(ST_BET_DATA_WIN5 betData, int waitMilliSeconds) {
		ST_BET_DATA_WIN5.ByValue value = new ST_BET_DATA_WIN5.ByValue();
		value.kingaku = betData.kingaku;
		value.youbi = betData.youbi;
		value.umabanNo = betData.umabanNo;
		return m_iPatHelperInvoker.BetWin5(value, (short)waitMilliSeconds);
	}

	//オッズ取得(中央競馬・地方競馬・海外競馬に対応)
	public int GetOdds(int place, int raceNo, int shikibetsu, ST_ODDS_DATA oddsData) {

		ST_ODDS_DATA_INTERNAL tempOdds = new ST_ODDS_DATA_INTERNAL();

		int returnValue = m_iPatHelperInvoker.GetOdds((short)place, (byte)raceNo, (byte)shikibetsu, tempOdds);

		oddsData.place = tempOdds.place;
		oddsData.raceNo = tempOdds.raceNo;
		oddsData.oddsTime = ByteArrayToString(tempOdds.oddsTime);
		oddsData.detailCount = tempOdds.detailCount;
		oddsData.oddsDetail = new ST_ODDS_DETAIL[Math.max(tempOdds.detailCount, 0)];

		// 取得失敗・明細なしはここで解放して戻る
		if ((returnValue & 1) != 1 || tempOdds.detailCount <= 0 || tempOdds.detailData == null) {
			m_iPatHelperInvoker.ReleaseOddsData(tempOdds);
			return returnValue;
		}

		// ポインターからオッズ明細リストを取得する
		ST_ODDS_DETAIL_LIST_INTERNAL detailList = new ST_ODDS_DETAIL_LIST_INTERNAL(tempOdds.detailData, tempOdds.detailCount);
		for (int i = 0; i < tempOdds.detailCount; i++) {
			oddsData.oddsDetail[i] = detailList.detailList[i];
		}

		// 取得と同時にネイティブ側のメモリを解放する
		m_iPatHelperInvoker.ReleaseOddsData(tempOdds);

		return returnValue;
	}

	//出馬表取得(中央競馬・地方競馬・海外競馬に対応)
	public int GetRaceCard(int place, int raceNo, ST_RACECARD_DATA raceCard) {

		ST_RACECARD_DATA_INTERNAL tempRaceCard = new ST_RACECARD_DATA_INTERNAL();

		int returnValue = m_iPatHelperInvoker.GetRaceCard((short)place, (byte)raceNo, tempRaceCard);

		raceCard.place = tempRaceCard.place;
		raceCard.raceNo = tempRaceCard.raceNo;
		raceCard.oddsTime = ByteArrayToString(tempRaceCard.oddsTime);
		raceCard.entryCount = tempRaceCard.entryCount;
		raceCard.entries = new ST_ENTRY_DETAIL[Math.max(tempRaceCard.entryCount, 0)];
		// レース名はUTF-8のため専用ヘルパーで変換する(oddsTimeはascii)
		raceCard.raceName = Utf8ToString(tempRaceCard.raceName);
		// 発売締切時刻("HH:MM")と発売状態。海外開催でも取得できる
		raceCard.deadline = ByteArrayToString(tempRaceCard.deadline);
		raceCard.raceStatus = tempRaceCard.raceStatus;

		// 取得失敗・明細なしはここで解放して戻る
		if ((returnValue & 1) != 1 || tempRaceCard.entryCount <= 0 || tempRaceCard.entryData == null) {
			m_iPatHelperInvoker.ReleaseRaceCardData(tempRaceCard);
			return returnValue;
		}

		// ポインターから出走馬明細リストを取得する
		ST_ENTRY_DETAIL_LIST_INTERNAL entryList = new ST_ENTRY_DETAIL_LIST_INTERNAL(tempRaceCard.entryData, tempRaceCard.entryCount);
		for (int i = 0; i < tempRaceCard.entryCount; i++) {
			raceCard.entries[i] = entryList.entryList[i];
		}

		// 取得と同時にネイティブ側のメモリを解放する
		m_iPatHelperInvoker.ReleaseRaceCardData(tempRaceCard);

		return returnValue;
	}

	//WIN5をセレクト/ランダムで購入する(中央競馬のみ)
	//買い目はサーバが生成してそのまま購入されるため、内容を事前に確認することはできない
	public int BetWin5Auto(int mode, String axisUmaban, int betCount, int kingaku,
			int year, int month, int day) {

		return m_iPatHelperInvoker.BetWin5Auto((byte)mode, axisUmaban, (short)betCount,
				kingaku, (short)year, (byte)month, (byte)day);
	}

	//ログコールバックの登録(nullで解除)
	//解除の直後も実行中の呼び出しが短時間残る可能性があるため、
	//コールバックの寿命は Logout 完了後まで保持すること
	public void SetLogCallback(LogCallback callback, int minLevel) {

		m_logCallback = callback;
		m_iPatHelperInvoker.SetLogCallback(callback, minLevel);
	}

	//お知らせ取得
	//ログイン済みのセッションが必要(中央優先、失敗時は地方へフォールバック)。
	//お知らせが無い場合は message が空文字・itemCount が 0 で成功を返す。
	public int GetNotice(ST_NOTICE_DATA notice) {

		ST_NOTICE_DATA_INTERNAL tempNotice = new ST_NOTICE_DATA_INTERNAL();

		int returnValue = m_iPatHelperInvoker.GetNotice(tempNotice);

		notice.message = Utf8ToString(tempNotice.message);
		notice.noticeNo = Utf8ToString(tempNotice.noticeNo);
		notice.noticeType = Utf8ToString(tempNotice.noticeType);
		notice.itemCount = tempNotice.itemCount;
		notice.items = new ST_NOTICE_ITEM[Math.max(tempNotice.itemCount, 0)];

		// 取得失敗・一覧なしはここで解放して戻る
		if ((returnValue & ReturnValue.SUCCESS) != ReturnValue.SUCCESS
				|| tempNotice.itemCount <= 0 || tempNotice.itemData == null) {
			m_iPatHelperInvoker.ReleaseNoticeData(tempNotice);
			return returnValue;
		}

		// ポインターからお知らせ一覧を取得する
		ST_NOTICE_ITEM_LIST_INTERNAL itemList = new ST_NOTICE_ITEM_LIST_INTERNAL(tempNotice.itemData, tempNotice.itemCount);
		for (int i = 0; i < tempNotice.itemCount; i++) {
			ST_NOTICE_ITEM_INTERNAL rawItem = itemList.itemList[i];

			ST_NOTICE_ITEM item = new ST_NOTICE_ITEM();
			item.title = Utf8ToString(rawItem.title);
			item.date = Utf8ToString(rawItem.date);
			item.url = Utf8ToString(rawItem.url);
			item.icon = Utf8ToString(rawItem.icon);
			item.color = Utf8ToString(rawItem.color);
			notice.items[i] = item;
		}

		// 取得と同時にネイティブ側のメモリを解放する
		m_iPatHelperInvoker.ReleaseNoticeData(tempNotice);

		return returnValue;
	}

	//オッズ更新時刻(byte[8]、終端まで)を文字列へ変換する
	private static String ByteArrayToString(byte[] bytes) {
		int length = 0;
		while (length < bytes.length && bytes[length] != 0) {
			length++;
		}
		return new String(bytes, 0, length, java.nio.charset.StandardCharsets.US_ASCII);
	}

	//馬名等(byte[]、UTF-8、終端まで)を文字列へ変換する
	public static String Utf8ToString(byte[] bytes) {
		int length = 0;
		while (length < bytes.length && bytes[length] != 0) {
			length++;
		}
		return new String(bytes, 0, length, java.nio.charset.StandardCharsets.UTF_8);
	}
}
